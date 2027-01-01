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

import de.datenente.cyberente.modes.PlayMode;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Money that is to become an item.
 *
 * @param number of the item, random
 * @param reason for the log
 * @param key an item with a key is made only once on all servers
 * @param mode whose money it is, now and when it is paid in
 * @param payer {@code null}: the money is new
 * @param owner who gets the item, {@code null} for nobody in particular
 */
record CoinIssue(
        UUID number,
        long amount,
        String reason,
        String key,
        PlayMode mode,
        @Nullable UUID payer,
        @Nullable UUID owner) {

    static final String WITHDRAW = "coin withdraw";

    CoinIssue {
        if (amount < 1 || amount > CoinItems.MAX_AMOUNT) {
            throw new IllegalArgumentException("Amount " + amount + " is not 1.." + CoinItems.MAX_AMOUNT);
        }
        BookingRequest.checkKey(key);
        reason = BookingRequest.shortened(reason);
    }

    /** A player turns own money into an item. */
    static CoinIssue withdraw(PlayMode mode, UUID player, long amount) {
        return new CoinIssue(UUID.randomUUID(), amount, WITHDRAW, BookingRequest.newKey(), mode, player, player);
    }

    /** The server pays. */
    static CoinIssue gift(PlayMode mode, @Nullable UUID owner, long amount, String reason, String key) {
        return new CoinIssue(UUID.randomUUID(), amount, reason, key, mode, null, owner);
    }
}
