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

import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * When a transaction is started again because servers got in each other's way.
 *
 * @param errorCodes of MariaDB that go away with another attempt
 */
public record RetryRule(Set<Integer> errorCodes) {

    /** Deadlock, lock wait timeout, row changed since it was read: MariaDB asks to start the transaction again. */
    public static final RetryRule CONFLICT = new RetryRule(Set.of(1213, 1205, 1020));

    /**
     * Also a key that is taken: another server wrote the same at the same moment, the next attempt sees that. Not for
     * money, its keys say that something is booked already.
     */
    public static final RetryRule CONFLICT_OR_TAKEN_KEY = new RetryRule(Set.of(1213, 1205, 1020, 1062));

    private static final int MAX_ATTEMPTS = 8;
    private static final int MAX_PAUSE_MILLIS = 40;

    /** Waits a moment if another attempt makes sense, else throws the failure. @param attempt from 1 */
    public void pauseOrThrow(int attempt, RuntimeException failure) {
        if (attempt >= MAX_ATTEMPTS || !isTryAgain(failure)) throw failure;
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(1, MAX_PAUSE_MILLIS));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new DatabaseUnavailableException("Database is closed.", ex);
        }
    }

    boolean isTryAgain(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && this.errorCodes.contains(sql.getErrorCode())) return true;
        }
        return false;
    }
}
