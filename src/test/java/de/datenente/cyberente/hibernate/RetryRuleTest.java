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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;

class RetryRuleTest {

    private static RuntimeException failure(int code) {
        return new RuntimeException(new SQLException("test", "40001", code));
    }

    @Test
    void onlyConflictsAreTriedAgain() {
        assertTrue(RetryRule.CONFLICT.isTryAgain(failure(1213)));
        assertFalse(RetryRule.CONFLICT.isTryAgain(failure(1064)));
        assertFalse(RetryRule.CONFLICT.isTryAgain(new IllegalStateException()));
    }

    @Test
    void aTakenKeyIsNoConflictForMoney() {
        assertFalse(RetryRule.CONFLICT.isTryAgain(failure(1062)));
        assertTrue(RetryRule.CONFLICT_OR_TAKEN_KEY.isTryAgain(failure(1062)));
    }

    @Test
    void theLastAttemptFails() {
        RuntimeException conflict = failure(1213);
        assertDoesNotThrow(() -> RetryRule.CONFLICT.pauseOrThrow(7, conflict));
        assertSame(conflict, assertThrows(RuntimeException.class, () -> RetryRule.CONFLICT.pauseOrThrow(8, conflict)));
    }
}
