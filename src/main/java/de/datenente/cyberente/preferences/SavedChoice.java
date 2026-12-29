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
package de.datenente.cyberente.preferences;

import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/**
 * What a player chose for a {@link Setting}, as it is saved.
 *
 * @param changedAt milliseconds since 1970, by the clock of the server where he chose. The newest one counts, also if the
 *     database was away in between. 0 for a value from before the shared settings
 * @param value null if he took his choice back
 */
record SavedChoice(long changedAt, @Nullable String value) {

    private static final char SEPARATOR = '=';

    /** For a choice right now, newer than the one before even if a clock is wrong. */
    static SavedChoice now(@Nullable String value, @Nullable SavedChoice before) {
        long now = System.currentTimeMillis();
        return new SavedChoice(before == null ? now : Math.max(now, before.changedAt + 1), value);
    }

    boolean isNewerThan(SavedChoice other) {
        return this.changedAt > other.changedAt;
    }

    // region Text
    String toText() {
        return this.value == null ? String.valueOf(this.changedAt) : this.changedAt + "" + SEPARATOR + this.value;
    }

    static Optional<SavedChoice> parse(@Nullable String text) {
        if (text == null) return Optional.empty();
        int end = text.indexOf(SEPARATOR);
        try {
            long changedAt = Long.parseLong(end < 0 ? text : text.substring(0, end));
            return Optional.of(new SavedChoice(changedAt, end < 0 ? null : text.substring(end + 1)));
        } catch (NumberFormatException ex) {
            // Not written by us: as if nothing was there
            return Optional.empty();
        }
    }
    // endregion
}
