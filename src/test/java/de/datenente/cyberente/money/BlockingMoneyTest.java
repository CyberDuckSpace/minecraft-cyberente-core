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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BlockingMoneyTest {

    private static final BookingRequest REQUEST = BookingRequest.withdraw(new UUID(0, 1), 5, "vault", "key");
    private static final Booking DONE = new Booking(Booking.Status.BOOKED, new Balance(3, 1), null);

    private final MoneyService money = mock(MoneyService.class);
    private final BlockingMoney blocking = new BlockingMoney(this.money, Duration.ofMillis(30));
    private final CompletableFuture<Booking> answer = new CompletableFuture<>();
    private final AtomicReference<BooleanSupplier> mayCommit = new AtomicReference<>();

    @BeforeEach
    void answers() {
        when(this.money.isAvailable()).thenReturn(true);
        when(this.money.book(eq(REQUEST), any())).thenAnswer(call -> {
            this.mayCommit.set(call.getArgument(1));
            return this.answer;
        });
    }

    @Test
    void anAnswerInTimeIsGiven() {
        this.answer.complete(DONE);
        assertEquals(Optional.of(DONE), this.blocking.book(this.money, REQUEST));
        assertTrue(this.blocking.isReady());
    }

    @Test
    void afterATimeoutTheBookingMayNotCommitAnyMore() {
        assertEquals(Optional.empty(), this.blocking.book(this.money, REQUEST));
        assertFalse(this.mayCommit.get().getAsBoolean());
    }

    @Test
    void afterATimeoutNobodyWaitsForAWhile() {
        this.blocking.book(this.money, REQUEST);
        assertFalse(this.blocking.isReady());
        assertEquals(Optional.empty(), this.blocking.book(this.money, REQUEST));
        assertEquals(Optional.empty(), this.blocking.read(() -> CompletableFuture.completedFuture(1)));
        verify(this.money, times(1)).book(any(), any());
    }

    @Test
    void aCommitThatHangsIsTakenBackLater() {
        when(this.money.book(eq(REQUEST), any())).thenAnswer(call -> {
            BooleanSupplier decision = call.getArgument(1);
            assertTrue(decision.getAsBoolean());
            // Tried again after a lost connection
            assertTrue(decision.getAsBoolean());
            return this.answer;
        });
        assertEquals(Optional.empty(), this.blocking.book(this.money, REQUEST));
        verify(this.money, never()).book(eq(REQUEST.reversed()), any());
        this.answer.complete(DONE);
        verify(this.money).book(eq(REQUEST.reversed()), any());
    }

    @Test
    void failuresAndAMissingDatabaseGiveNothing() {
        this.answer.completeExceptionally(new IllegalStateException());
        assertEquals(Optional.empty(), this.blocking.book(this.money, REQUEST));
        when(this.money.isAvailable()).thenReturn(false);
        assertEquals(Optional.empty(), this.blocking.read(() -> CompletableFuture.completedFuture(1)));
    }
}
