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

import de.datenente.cyberente.messages.CoinSymbol;
import net.kyori.adventure.text.Component;

/**
 * The part {@code money} of {@code config.json}; an amount of 0 switches that way of earning off.
 *
 * @param currency name of the currency
 * @param symbol whether players see a coin instead of the name behind an amount
 * @param startingBalance once per player
 * @param dailyReward once per day and player
 * @param playtimeReward each time a player was active for {@code playtimeMinutes}
 * @param bank each server has its own money and pays starting balance and daily reward itself; the bank is shared
 * @param topLimit players in {@code /coins top}
 */
public record MoneySettings(
        String currency,
        boolean symbol,
        int startingBalance,
        int dailyReward,
        int playtimeReward,
        int playtimeMinutes,
        boolean bank,
        int topLimit) {

    /** The coin of our resource pack shows them, so no other currency gets it unless an admin says so. */
    public static final String SPACE_COINS = "Space Coins";

    /** With the symbol if it is {@link #SPACE_COINS}. */
    public MoneySettings(
            String currency,
            int startingBalance,
            int dailyReward,
            int playtimeReward,
            int playtimeMinutes,
            boolean bank,
            int topLimit) {
        this(
                currency,
                hasSymbol(currency),
                startingBalance,
                dailyReward,
                playtimeReward,
                playtimeMinutes,
                bank,
                topLimit);
    }

    /** What counts until an admin decides. */
    public static boolean hasSymbol(String currency) {
        return currency.equals(SPACE_COINS);
    }

    // region With the name: console, logs and other plugins
    /** For prices and bookings, always the exact amount: {@code 100k Space Coins}, {@code 1.234 Space Coins}. */
    public String format(long amount) {
        return ShortNumbers.exact(amount) + " " + this.currency;
    }

    /** For a glance at a balance, small change is left out: {@code 1,2k Space Coins}. */
    public String formatShort(long balance) {
        return ShortNumbers.cut(balance) + " " + this.currency;
    }

    /** For who wants to know it: {@code 1,2k Space Coins (1.234)}. */
    public String formatBoth(long balance) {
        return formatShort(balance) + exactly(balance);
    }
    // endregion

    // region For players
    /** {@link #format} with the {@link CoinSymbol}. */
    public Component text(long amount) {
        return withCurrency(ShortNumbers.exact(amount));
    }

    /** {@link #formatShort} with the {@link CoinSymbol}. */
    public Component textShort(long balance) {
        return withCurrency(ShortNumbers.cut(balance));
    }

    /** {@link #formatBoth} with the {@link CoinSymbol}. */
    public Component textBoth(long balance) {
        Component text = textShort(balance);
        String exactly = exactly(balance);
        return exactly.isEmpty() ? text : Component.textOfChildren(text, Component.text(exactly));
    }

    private Component withCurrency(String number) {
        return this.symbol
                ? Component.text(number + " ").append(CoinSymbol.of(this.currency))
                : Component.text(number + " " + this.currency);
    }
    // endregion

    /** Empty if nothing was left out. */
    private static String exactly(long balance) {
        return ShortNumbers.isExact(balance) ? "" : " (" + ShortNumbers.full(balance) + ")";
    }
}
