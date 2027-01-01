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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class MoneySettingsTest {

    private final MoneySettings settings = new MoneySettings("Space Coins", 0, 0, 0, 1, false, 10);

    @Test
    void pricesAreShortOnlyIfNothingIsLeftOut() {
        assertEquals("0 Space Coins", this.settings.format(0));
        assertEquals("999 Space Coins", this.settings.format(999));
        assertEquals("1k Space Coins", this.settings.format(1_000));
        assertEquals("1,5k Space Coins", this.settings.format(1_500));
        assertEquals("100k Space Coins", this.settings.format(100_000));
        assertEquals("1M Space Coins", this.settings.format(1_000_000));
        assertEquals("1.234 Space Coins", this.settings.format(1_234));
        assertEquals("1.250.000 Space Coins", this.settings.format(1_250_000));
    }

    @Test
    void balancesAreCutOffAndNeverRoundedUp() {
        assertEquals("1,2k Space Coins", this.settings.formatShort(1_299));
        assertEquals("999,9k Space Coins", this.settings.formatShort(999_999));
        assertEquals("1,2M Space Coins", this.settings.formatShort(1_250_000));
        assertEquals("2,5B Space Coins", this.settings.formatShort(2_500_000_000L));
        assertEquals("1.000T Space Coins", this.settings.formatShort(Amounts.MAX));
    }

    @Test
    void whoAsksSeesWhatWasCutOff() {
        assertEquals("1,2k Space Coins (1.234)", this.settings.formatBoth(1_234));
        assertEquals("100k Space Coins", this.settings.formatBoth(100_000));
        assertEquals("12 Space Coins", this.settings.formatBoth(12));
    }

    @Test
    void playersGetTheSymbolWithTheNameBehindIt() {
        assertEquals("1.234 Space Coins", plain(this.settings.text(1_234)));
        assertEquals("1,2k Space Coins", plain(this.settings.textShort(1_234)));
        assertEquals("1,2k Space Coins (1.234)", plain(this.settings.textBoth(1_234)));
        assertEquals("5 Space Coins", plain(this.settings.textBoth(5)));
        assertTrue(hasSymbol(this.settings.text(5)));
        assertTrue(hasSymbol(this.settings.textBoth(1_234)));
    }

    @Test
    void anotherCurrencyGetsTheSymbolOnlyIfItIsMeantTo() {
        MoneySettings taler = new MoneySettings("Taler", 0, 0, 0, 1, false, 10);
        assertEquals(Component.text("5 Taler"), taler.text(5));
        assertEquals(Component.text("1,2k Taler"), taler.textShort(1_234));
        assertTrue(hasSymbol(new MoneySettings("Taler", true, 0, 0, 0, 1, false, 10).text(5)));
        assertFalse(hasSymbol(new MoneySettings("Space Coins", false, 0, 0, 0, 1, false, 10).text(5)));
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    private static boolean hasSymbol(Component text) {
        return GsonComponentSerializer.gson().serialize(text).contains("cyberente.coin");
    }
}
