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

import de.datenente.cyberente.modes.PlayMode;
import org.jspecify.annotations.Nullable;

/**
 * Answer to paying an item in.
 *
 * @param amount what the item is or was worth, 0 if it is unknown
 * @param mode whose money it is or was, the main one if it is unknown
 * @param balance of the player afterwards, only if it was paid
 */
record Redemption(
        Status status, long amount, PlayMode mode, @Nullable Balance balance) {

    /** What happened. */
    enum Status {
        /** The player has the money, the item is worth nothing now. */
        PAID,
        /** The same player paid it in before. */
        ALREADY_YOURS,
        /** Somebody else paid it in before: this is a copy. */
        COPY,
        /** It is for another mode than the one it was to be paid in; the item keeps its worth. */
        OTHER_MODE,
        /** Not made by a server of this database. */
        UNKNOWN,
        /** The player would have more than {@link Amounts#MAX}; the item keeps its worth. */
        ACCOUNT_FULL
    }
}
