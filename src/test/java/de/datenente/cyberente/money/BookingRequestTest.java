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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BookingRequestTest {

    private static final UUID ANNA = new UUID(0, 1);
    private static final UUID BEN = new UUID(0, 2);

    @Test
    void accountsAreAlwaysLockedInTheSameOrder() {
        BookingRequest there = new BookingRequest(ANNA, BEN, 5, "pay", "a");
        BookingRequest back = new BookingRequest(BEN, ANNA, 5, "pay", "b");
        assertEquals(List.of(ANNA, BEN), List.copyOf(there.changes().keySet()));
        assertEquals(List.of(ANNA, BEN), List.copyOf(back.changes().keySet()));
        assertEquals(List.of(-5L, 5L), List.copyOf(there.changes().values()));
        assertEquals(List.of(5L, -5L), List.copyOf(back.changes().values()));
    }

    @Test
    void impossibleBookingsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new BookingRequest(ANNA, ANNA, 5, "pay", "a"));
        assertThrows(IllegalArgumentException.class, () -> new BookingRequest(null, null, 5, "pay", "a"));
        assertThrows(IllegalArgumentException.class, () -> BookingRequest.deposit(ANNA, 0, "x", "a"));
        for (String key : new String[] {"", "mit leer", "\u00E4", "x".repeat(151)}) {
            assertThrows(IllegalArgumentException.class, () -> BookingRequest.deposit(ANNA, 1, "x", key), key);
        }
    }

    @Test
    void longReasonsAreCut() {
        String reason = "r".repeat(500);
        assertEquals(
                BookingRequest.MAX_REASON,
                BookingRequest.deposit(ANNA, 1, reason, "a").reason().length());
    }

    @Test
    void takingBackHasItsOwnKey() {
        BookingRequest back = BookingRequest.withdraw(ANNA, 5, "vault", "a").reversed();
        assertEquals(new BookingRequest(null, ANNA, 5, "undo:vault", "undo:a"), back);
    }

    @Test
    void olderBalancesDoNotReplaceNewerOnes() {
        Balance old = new Balance(10, 1);
        Balance current = new Balance(5, 2);
        assertEquals(current, Balance.newer(old, current));
        assertEquals(current, Balance.newer(current, old));
    }

    @Test
    void onlyConflictsOfTwoServersAreTriedAgain() {
        assertTrue(MoneyTransactions.isTryAgain(new RuntimeException(new SQLException("deadlock", "40001", 1213))));
        assertFalse(MoneyTransactions.isTryAgain(new RuntimeException(new SQLException("syntax", "42000", 1064))));
        assertFalse(MoneyTransactions.isTryAgain(new IllegalStateException()));
    }
}
