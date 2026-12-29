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

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class HistoryPageTest {

    @Test
    void aPageIsAWholeNumber() {
        assertEquals(OptionalInt.of(3), HistoryPage.parse("3"));
        assertEquals(OptionalInt.of(0), HistoryPage.parse("0"));
        assertEquals(OptionalInt.of(-2), HistoryPage.parse("-2"));
        assertEquals(OptionalInt.of(Integer.MAX_VALUE), HistoryPage.parse("99999999999999999999"));
        assertEquals(OptionalInt.of(1), HistoryPage.parse("-99999999999999999999"));
        for (String text : new String[] {"", "Ben", "1.5", "2a", "-", " 1"}) {
            assertEquals(OptionalInt.empty(), HistoryPage.parse(text), text);
        }
    }

    @Test
    void theLastPageMayBeShort() {
        assertEquals(1, HistoryPage.pages(0, HistoryPage.SIZE));
        assertEquals(1, HistoryPage.pages(HistoryPage.SIZE, HistoryPage.SIZE));
        assertEquals(2, HistoryPage.pages(HistoryPage.SIZE + 1L, HistoryPage.SIZE));
        assertEquals(Integer.MAX_VALUE, HistoryPage.pages(Long.MAX_VALUE, HistoryPage.SIZE));
    }

    @Test
    void aPageThatDoesNotExistBecomesTheNearest() {
        assertEquals(1, HistoryPage.nearest(-5, 3));
        assertEquals(1, HistoryPage.nearest(0, 3));
        assertEquals(2, HistoryPage.nearest(2, 3));
        assertEquals(3, HistoryPage.nearest(Integer.MAX_VALUE, 3));
    }
}
