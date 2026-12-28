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

import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Money that is to be moved.
 *
 * @param payer {@code null}: the money is new
 * @param receiver {@code null}: the money is gone
 * @param reason for the log
 * @param key a booking with a key happens only once on all servers
 */
record BookingRequest(@Nullable UUID payer, @Nullable UUID receiver, long amount, String reason, String key) {

    static final int MAX_REASON = 100;

    private static final Pattern KEY = Pattern.compile("[\\x21-\\x7e]{1,150}");
    private static final String UNDO = "undo:";

    BookingRequest {
        Amounts.checked(amount);
        if (payer == null && receiver == null) throw new IllegalArgumentException("Nobody to book for");
        if (payer != null && payer.equals(receiver)) throw new IllegalArgumentException("Payer is also the receiver");
        checkKey(key);
        reason = shortened(reason);
    }

    static void checkKey(String key) {
        if (KEY.matcher(key).matches()) return;
        throw new IllegalArgumentException("Booking key needs 1 to 150 ASCII characters without spaces: " + key);
    }

    /** As long as the log takes it. */
    static String shortened(String reason) {
        return reason.length() > MAX_REASON ? reason.substring(0, MAX_REASON) : reason;
    }

    static BookingRequest deposit(UUID player, long amount, String reason, String key) {
        return new BookingRequest(null, player, amount, reason, key);
    }

    static BookingRequest withdraw(UUID player, long amount, String reason, String key) {
        return new BookingRequest(player, null, amount, reason, key);
    }

    /** A key for a booking that may happen any number of times. */
    static String newKey() {
        return UUID.randomUUID().toString();
    }

    /** The booking that takes this one back. */
    BookingRequest reversed() {
        return new BookingRequest(this.receiver, this.payer, this.amount, UNDO + this.reason, UNDO + this.key);
    }

    /** Change per account, always in the same order: two transfers against each other then do not block each other. */
    SortedMap<UUID, Long> changes() {
        SortedMap<UUID, Long> changes = new TreeMap<>();
        if (this.payer != null) changes.put(this.payer, -this.amount);
        if (this.receiver != null) changes.put(this.receiver, this.amount);
        return changes;
    }
}
