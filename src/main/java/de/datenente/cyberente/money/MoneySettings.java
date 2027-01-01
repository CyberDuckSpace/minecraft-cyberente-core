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

/**
 * The part {@code money} of {@code config.json}; an amount of 0 switches that way of earning off.
 *
 * @param currency name of the currency
 * @param startingBalance once per player
 * @param dailyReward once per day and player
 * @param playtimeReward each time a player was active for {@code playtimeMinutes}
 * @param bank each server has its own money and pays starting balance and daily reward itself; the bank is shared
 * @param topLimit players in {@code /coins top}
 */
public record MoneySettings(
        String currency,
        int startingBalance,
        int dailyReward,
        int playtimeReward,
        int playtimeMinutes,
        boolean bank,
        int topLimit) {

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
        String text = formatShort(balance);
        return ShortNumbers.isExact(balance) ? text : text + " (" + ShortNumbers.full(balance) + ")";
    }
}
