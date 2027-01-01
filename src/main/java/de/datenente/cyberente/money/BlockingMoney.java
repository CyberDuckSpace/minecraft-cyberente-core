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
package de.datenente.cyberente.money;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Waits for the database, for the synchronous API of Vault. The wait is short, and an answer that comes too late must
 * not move money any more: the caller was already told that it failed.
 */
final class BlockingMoney {

    static final Duration WAIT = Duration.ofSeconds(1);
    /** After a timeout nobody waits again for a while, or a shop would freeze the server with every click. */
    static final Duration REST = Duration.ofSeconds(10);

    private final MoneyService money;
    private final Duration wait;

    /** {@link System#nanoTime()} until which nothing is asked, {@code null} = ask. */
    private final AtomicReference<@Nullable Long> restUntil = new AtomicReference<>();

    /** Who decides about a booking first: the database thread with the commit or the caller with the timeout. */
    private enum Decision {
        COMMIT,
        CANCEL
    }

    BlockingMoney(MoneyService money, Duration wait) {
        this.money = money;
        this.wait = wait;
    }

    /** Empty if there is no answer in time. */
    <T> Optional<T> read(Supplier<CompletableFuture<T>> query) {
        if (!this.isReady()) return Optional.empty();
        try {
            return Optional.of(this.get(query.get()));
        } catch (ExecutionException ex) {
            // Already logged by the database
            return Optional.empty();
        } catch (TimeoutException ex) {
            this.rest();
            return Optional.empty();
        }
    }

    /**
     * Empty if nothing was booked because the database is gone or too slow.
     *
     * @param money of the mode it is for
     */
    Optional<Booking> book(MoneyService money, BookingRequest request) {
        if (!this.isReady()) return Optional.empty();
        AtomicReference<@Nullable Decision> decision = new AtomicReference<>();
        CompletableFuture<Booking> booking = money.book(
                request, () -> decision.compareAndSet(null, Decision.COMMIT) || decision.get() == Decision.COMMIT);
        try {
            return Optional.of(this.get(booking));
        } catch (ExecutionException ex) {
            return Optional.empty();
        } catch (TimeoutException ex) {
            this.rest();
            if (decision.compareAndSet(null, Decision.CANCEL)) return Optional.empty();
        }
        // The commit is on its way, so the answer has to be there in a moment
        try {
            return Optional.of(this.get(booking));
        } catch (ExecutionException ex) {
            return Optional.empty();
        } catch (TimeoutException ex) {
            booking.thenAccept(late -> takeBack(money, request, late));
            return Optional.empty();
        }
    }

    private static void takeBack(MoneyService money, BookingRequest request, Booking late) {
        if (late.isDone()) money.book(request.reversed(), () -> true);
    }

    private <T> T get(CompletableFuture<T> future) throws ExecutionException, TimeoutException {
        try {
            return future.get(this.wait.toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw (TimeoutException) new TimeoutException("Interrupted").initCause(ex);
        }
    }

    boolean isReady() {
        Long until = this.restUntil.get();
        return this.money.isAvailable() && (until == null || System.nanoTime() - until > 0);
    }

    private void rest() {
        this.restUntil.set(System.nanoTime() + REST.toNanos());
    }
}
