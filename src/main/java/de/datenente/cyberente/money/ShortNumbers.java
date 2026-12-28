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

import java.util.Locale;

/** Large numbers as they are read quickly: {@code 100k}, {@code 1,5M}. One decimal at most. */
final class ShortNumbers {

    private static final long STEP = 1000;
    /** One for each {@link #STEP}, enough for {@link Amounts#MAX}. */
    private static final String[] UNITS = {"k", "M", "B", "T"};

    private ShortNumbers() {}

    /** Short only if it says the same, for prices and bookings: 100000 is {@code 100k}, 1234 is {@code 1.234}. */
    static String exact(long number) {
        return isExact(number) ? cut(number) : full(number);
    }

    /** Always short, the rest is cut off and never rounded up: nobody should seem to have more than they do. */
    static String cut(long number) {
        if (number < STEP) return full(number);
        int index = index(number);
        long tenths = number / (unit(index) / 10);
        String decimal = tenths % 10 == 0 ? "" : "," + tenths % 10;
        return full(tenths / 10) + decimal + UNITS[index];
    }

    /** Whether {@link #cut} leaves nothing out. */
    static boolean isExact(long number) {
        return number < STEP || number % (unit(index(number)) / 10) == 0;
    }

    static String full(long number) {
        return String.format(Locale.GERMANY, "%,d", number);
    }

    private static int index(long number) {
        int index = 0;
        while (index < UNITS.length - 1 && number / unit(index) >= STEP) index++;
        return index;
    }

    private static long unit(int index) {
        long unit = STEP;
        for (int step = 0; step < index; step++) unit *= STEP;
        return unit;
    }
}
