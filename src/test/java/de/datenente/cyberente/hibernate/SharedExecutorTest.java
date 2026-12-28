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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SharedExecutorTest {

    private final ExecutorService threads = Executors.newFixedThreadPool(1);
    private final SharedExecutor first = new SharedExecutor(this.threads);
    private final SharedExecutor second = new SharedExecutor(this.threads);

    @AfterEach
    void stop() {
        this.threads.shutdownNow();
    }

    @Test
    void shutdownFinishesQueuedWorkAndLeavesTheOthersAlone() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        this.first.execute(() -> await(start));
        AtomicBoolean queued = new AtomicBoolean();
        this.first.execute(() -> queued.set(true));
        this.first.shutdown();
        assertThrows(RejectedExecutionException.class, () -> this.first.execute(() -> {}));
        assertFalse(this.first.awaitTermination(20, TimeUnit.MILLISECONDS));

        start.countDown();
        assertTrue(this.first.awaitTermination(5, TimeUnit.SECONDS));
        assertTrue(queued.get());
        assertEquals("works", this.second.submit(() -> "works").get(5, TimeUnit.SECONDS));
    }

    @Test
    void shutdownNowInterruptsOnlyItsOwnWork() throws Exception {
        CountDownLatch running = new CountDownLatch(1);
        AtomicBoolean interrupted = new AtomicBoolean();
        this.first.execute(() -> {
            running.countDown();
            interrupted.set(!await(new CountDownLatch(1)));
        });
        AtomicBoolean dropped = new AtomicBoolean(true);
        Runnable waiting = () -> dropped.set(false);
        this.first.execute(waiting);
        Future<Boolean> other = this.second.submit(() -> Thread.currentThread().isInterrupted());
        assertTrue(running.await(5, TimeUnit.SECONDS));

        assertEquals(List.of(waiting), this.first.shutdownNow());
        assertTrue(this.first.awaitTermination(5, TimeUnit.SECONDS));
        assertFalse(other.get(5, TimeUnit.SECONDS));
        assertTrue(interrupted.get());
        assertTrue(dropped.get());
    }

    @Test
    void refusedByTheThreadsCountsAsDone() {
        this.threads.shutdown();
        assertThrows(RejectedExecutionException.class, () -> this.first.execute(() -> {}));
        this.first.shutdown();
        assertTrue(this.first.isTerminated());
    }

    private static boolean await(CountDownLatch latch) {
        try {
            return latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            return false;
        }
    }
}
