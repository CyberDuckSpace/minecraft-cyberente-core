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

import org.jspecify.annotations.Nullable;

/**
 * Answer to a booking.
 *
 * @param payer balance of the payer afterwards, {@code null} for a deposit
 * @param receiver balance of the receiver afterwards, {@code null} for a withdrawal
 */
public record Booking(
        Status status, @Nullable Balance payer, @Nullable Balance receiver) {

    /** What happened. */
    public enum Status {
        /** The money was moved. */
        BOOKED,
        /** A booking with the same key was made before, nothing was moved this time. */
        ALREADY_BOOKED,
        /** The payer has too little, nothing was moved. */
        NOT_ENOUGH,
        /** The receiver would have more than {@link Amounts#MAX}, nothing was moved. */
        ACCOUNT_FULL
    }

    /** Whether the money of this booking is moved, now or by an earlier try with the same key. */
    public boolean isDone() {
        return this.status == Status.BOOKED || this.status == Status.ALREADY_BOOKED;
    }

    /** The balance of the player the booking was for; with a transfer that is the payer. */
    public long balance() {
        if (this.payer != null) return this.payer.amount();
        return this.receiver == null ? 0 : this.receiver.amount();
    }
}
