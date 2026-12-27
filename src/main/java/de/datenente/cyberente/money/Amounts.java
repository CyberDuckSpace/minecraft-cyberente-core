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

import java.util.OptionalLong;

/** Rules for amounts: whole numbers, never below zero, small enough that sums cannot overflow. */
public final class Amounts {

    /** The most one account can hold. A double (Vault) still shows every whole number up to here exactly. */
    public static final long MAX = 1_000_000_000_000_000L;

    /** Vault plugins calculate with doubles: 2.9999999999 means 3. */
    private static final double ROUNDING_ERROR = 1e-6;

    private Amounts() {}

    /** @return {@code amount} if it can be booked */
    static long checked(long amount) {
        if (amount < 1 || amount > MAX) throw new IllegalArgumentException("Amount " + amount + " is not 1.." + MAX);
        return amount;
    }

    /** What a player typed; empty if it is no whole number in {@code min..MAX}. */
    static OptionalLong parse(String text, long min) {
        try {
            long amount = Long.parseLong(text);
            return amount >= min && amount <= MAX ? OptionalLong.of(amount) : OptionalLong.empty();
        } catch (NumberFormatException ex) {
            return OptionalLong.empty();
        }
    }

    /** An amount of Vault; empty if it is negative, too large or has decimals (rounding would give or take money). */
    static OptionalLong whole(double amount) {
        if (Double.isNaN(amount) || amount < 0 || amount > MAX) return OptionalLong.empty();
        long rounded = Math.round(amount);
        return Math.abs(amount - rounded) <= ROUNDING_ERROR ? OptionalLong.of(rounded) : OptionalLong.empty();
    }
}
