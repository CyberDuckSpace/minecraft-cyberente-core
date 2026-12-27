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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class AmountsTest {

    @Test
    void onlyWholeNumbersInTheRangeAreRead() {
        assertEquals(OptionalLong.of(25), Amounts.parse("25", 1));
        assertEquals(OptionalLong.of(0), Amounts.parse("0", 0));
        assertEquals(OptionalLong.of(Amounts.MAX), Amounts.parse(String.valueOf(Amounts.MAX), 1));
        for (String bad :
                new String[] {"0", "-5", "1.5", "1e3", "", "viel", "9223372036854775808", "1000000000000001"}) {
            assertEquals(OptionalLong.empty(), Amounts.parse(bad, 1), bad);
        }
    }

    @Test
    void amountsOfVaultAreNotRounded() {
        assertEquals(OptionalLong.of(3), Amounts.whole(3));
        assertEquals(OptionalLong.of(3), Amounts.whole((0.1 + 0.2) * 10));
        assertEquals(OptionalLong.of(0), Amounts.whole(0));
        assertEquals(OptionalLong.of(Amounts.MAX), Amounts.whole(Amounts.MAX));
        for (double bad : new double[] {2.5, 0.01, -1, Double.NaN, Double.POSITIVE_INFINITY, 1e16}) {
            assertEquals(OptionalLong.empty(), Amounts.whole(bad), String.valueOf(bad));
        }
    }

    @Test
    void bookingsNeedAPositiveAmount() {
        assertThrows(IllegalArgumentException.class, () -> Amounts.checked(0));
        assertThrows(IllegalArgumentException.class, () -> Amounts.checked(-1));
        assertThrows(IllegalArgumentException.class, () -> Amounts.checked(Amounts.MAX + 1));
    }

    @Test
    void amountsAreShownInGerman() {
        MoneySettings settings = new MoneySettings("Space Coins", 0, 0, 0, 1, false, 10);
        assertEquals("1.234.567 Space Coins", settings.format(1_234_567));
        assertEquals("0 Space Coins", settings.format(0));
    }
}
