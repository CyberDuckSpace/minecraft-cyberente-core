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

import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.hibernate.Session;

/**
 * What this server has in memory of a shared database, for example the parties: reads it often, changes it, and starts
 * again after the database was away. Everything of the database runs on its threads.
 */
public final class SharedState {

    /** Brings the memory up to date. */
    @FunctionalInterface
    public interface Reader {
        /**
         * One at a time, on a database thread.
         *
         * @param again whether everything has to be read: at the start and after a failure, something may have been missed
         */
        void read(boolean again);
    }

    /** While the database is down. */
    private static final Duration RETRY_PERIOD = Duration.ofSeconds(5);

    private final Logger logger;
    private final String name;
    private final PluginDatabase database;
    private final Transactions transactions;
    private final Reader reader;
    private final AtomicBoolean submitted = new AtomicBoolean();
    private volatile boolean ready;

    // Guarded by this
    private boolean again = true;
    private boolean failed;
    private long failedAt;
    private boolean stopped;

    /** @param name of what it is, for the log, e.g. {@code Parties} */
    public SharedState(Logger logger, String name, PluginDatabase database, Transactions transactions, Reader reader) {
        this.logger = logger;
        this.name = name;
        this.database = database;
        this.transactions = transactions;
        this.reader = reader;
    }

    public void start(TaskScheduler scheduler, Duration period) {
        scheduler.runAsyncTimer(task -> submitRead(), Duration.ZERO, period);
    }

    /** Closes the database too. */
    public void stop() {
        synchronized (this) {
            this.stopped = true;
            this.ready = false;
        }
        this.database.close();
    }

    /** Whether the memory is current. */
    public boolean isReady() {
        return this.ready;
    }

    // region Read
    /** One at a time: a slow database must not pile them up. */
    private void submitRead() {
        if (!this.submitted.compareAndSet(false, true)) return;
        try {
            this.database.getExecutor().execute(() -> {
                try {
                    readNow();
                } finally {
                    this.submitted.set(false);
                }
            });
        } catch (RejectedExecutionException ex) {
            this.logger.fine("The database is closed already.");
        }
    }

    private synchronized void readNow() {
        if (this.stopped) return;
        if (this.failed && System.nanoTime() - this.failedAt <= RETRY_PERIOD.toNanos()) return;
        try {
            this.reader.read(this.again);
            if (this.failed) this.logger.info(this.name + " work again, the database is back.");
            this.again = false;
            this.failed = false;
            this.ready = true;
        } catch (RuntimeException ex) {
            fail(ex);
        }
    }

    private void fail(RuntimeException ex) {
        this.failedAt = System.nanoTime();
        this.ready = false;
        this.again = true;
        if (this.failed) return;
        this.failed = true;
        // The connection logs the rest itself
        if (ex instanceof DatabaseUnavailableException) {
            this.logger.warning(this.name + " do not work until the database is there: " + ex.getMessage());
        } else {
            this.logger.log(Level.WARNING, this.name + " do not work, trying again: " + ex.getMessage(), ex);
        }
    }
    // endregion

    /**
     * Changes the database in one transaction. The answer comes on a database thread, the memory already has the change
     * then; it fails if the database is down.
     *
     * @param action for the log, e.g. {@code invite a player}
     * @param changed whether the answer means that there is something new
     */
    public <T> CompletableFuture<T> change(String action, Function<Session, T> work, Predicate<T> changed) {
        try {
            return CompletableFuture.supplyAsync(() -> changeNow(action, work, changed), this.database.getExecutor());
        } catch (RejectedExecutionException ex) {
            return CompletableFuture.failedFuture(new DatabaseUnavailableException("Database is closed.", ex));
        }
    }

    private <T> T changeNow(String action, Function<Session, T> work, Predicate<T> changed) {
        try {
            T answer = this.transactions.run(work);
            if (changed.test(answer)) readNow();
            return answer;
        } catch (DatabaseUnavailableException ex) {
            this.logger.fine(this.name + ": could not " + action + ": " + ex.getMessage());
            throw ex;
        } catch (RuntimeException ex) {
            this.logger.log(Level.SEVERE, this.name + ": could not " + action, ex);
            throw ex;
        }
    }
}
