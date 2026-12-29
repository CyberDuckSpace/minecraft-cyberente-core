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

import java.util.List;
import java.util.OptionalInt;
import java.util.regex.Pattern;

/**
 * A part of the bookings of a player, newest first.
 *
 * @param number from 1
 * @param pages at least 1
 */
record HistoryPage(List<HistoryEntry> entries, int number, int pages) {

    /** In the console. */
    static final int SIZE = 8;

    private static final Pattern WHOLE_NUMBER = Pattern.compile("[+-]?\\d+");

    /** What a player typed; empty if it is no whole number. Numbers that are far too large become the largest one. */
    static OptionalInt parse(String text) {
        if (!WHOLE_NUMBER.matcher(text).matches()) return OptionalInt.empty();
        try {
            return OptionalInt.of(Integer.parseInt(text));
        } catch (NumberFormatException ex) {
            return OptionalInt.of(text.startsWith("-") ? 1 : Integer.MAX_VALUE);
        }
    }

    static int pages(long bookings, int size) {
        return Math.clamp(Math.ceilDiv(bookings, size), 1, Integer.MAX_VALUE);
    }

    /** The page itself or the nearest one that exists. */
    static int nearest(int wanted, int pages) {
        return Math.clamp(wanted, 1, pages);
    }
}
