/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.hibernate;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;

/**
 * The part of the database threads one plugin uses. Shutting it down only ends the work of that plugin, the threads go
 * on for the others.
 */
final class SharedExecutor extends AbstractExecutorService {

    private final Executor threads;

    // Guarded by this
    private final Set<Job> jobs = new LinkedHashSet<>();
    private boolean shutdown;

    SharedExecutor(Executor threads) {
        this.threads = threads;
    }

    @Override
    public void execute(Runnable command) {
        Job job = new Job(command);
        synchronized (this) {
            if (this.shutdown) throw new RejectedExecutionException("The database of this plugin is closed.");
            this.jobs.add(job);
        }
        try {
            this.threads.execute(job);
        } catch (RejectedExecutionException ex) {
            finished(job);
            throw ex;
        }
    }

    @Override
    public synchronized void shutdown() {
        this.shutdown = true;
    }

    @Override
    public synchronized List<Runnable> shutdownNow() {
        this.shutdown = true;
        List<Runnable> waiting = new ArrayList<>();
        for (Job job : List.copyOf(this.jobs)) {
            if (job.thread != null) {
                job.thread.interrupt();
            } else {
                this.jobs.remove(job);
                waiting.add(job.command);
            }
        }
        notifyAll();
        return waiting;
    }

    @Override
    public synchronized boolean isShutdown() {
        return this.shutdown;
    }

    @Override
    public synchronized boolean isTerminated() {
        return this.shutdown && this.jobs.isEmpty();
    }

    @Override
    public synchronized boolean awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
        long end = System.nanoTime() + unit.toNanos(timeout);
        while (!isTerminated()) {
            long left = end - System.nanoTime();
            if (left <= 0) return false;
            TimeUnit.NANOSECONDS.timedWait(this, left);
        }
        return true;
    }

    /** @return false if {@link #shutdownNow} dropped it */
    private synchronized boolean started(Job job) {
        if (!this.jobs.contains(job)) return false;
        job.thread = Thread.currentThread();
        return true;
    }

    private synchronized void finished(Job job) {
        // An interrupt was meant for this job, not for the next one on the thread
        if (job.thread != null) Thread.interrupted();
        job.thread = null;
        this.jobs.remove(job);
        notifyAll();
    }

    private final class Job implements Runnable {

        private final Runnable command;
        private @Nullable Thread thread;

        private Job(Runnable command) {
            this.command = command;
        }

        @Override
        public void run() {
            if (!started(this)) return;
            try {
                this.command.run();
            } finally {
                finished(this);
            }
        }
    }
}
