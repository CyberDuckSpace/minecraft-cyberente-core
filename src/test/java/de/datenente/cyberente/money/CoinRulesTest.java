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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import de.datenente.cyberente.modes.PlayMode;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CoinRulesTest {

    private static final UUID ANNA = new UUID(0, 1);

    @Test
    void anItemHoldsAWholeAmountInTheLimits() {
        assertEquals(1, CoinIssue.withdraw(PlayMode.MAIN, ANNA, 1).amount());
        assertEquals(
                CoinItems.MAX_AMOUNT,
                CoinIssue.withdraw(PlayMode.MAIN, ANNA, CoinItems.MAX_AMOUNT).amount());
        for (long amount : new long[] {0, -1, CoinItems.MAX_AMOUNT + 1L, Long.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> CoinIssue.withdraw(PlayMode.MAIN, ANNA, amount));
            assertThrows(
                    IllegalArgumentException.class, () -> CoinIssue.gift(PlayMode.MAIN, null, amount, "loot", "key"));
        }
    }

    @Test
    void everyItemHasItsOwnNumber() {
        assertNotEquals(
                CoinIssue.withdraw(PlayMode.MAIN, ANNA, 5).number(),
                CoinIssue.withdraw(PlayMode.MAIN, ANNA, 5).number());
    }

    @Test
    void nobodyPaysForAGift() {
        CoinIssue gift = CoinIssue.gift(PlayMode.MAIN, ANNA, 5, "r".repeat(500), "space:mission:1");
        assertNull(gift.payer());
        assertEquals(ANNA, gift.owner());
        assertEquals(BookingRequest.MAX_REASON, gift.reason().length());
        assertThrows(IllegalArgumentException.class, () -> CoinIssue.gift(PlayMode.MAIN, ANNA, 5, "loot", "mit leer"));
    }

    @Test
    void theMenuOffersWhatThePlayerCanPay() {
        assertEquals(List.of(), CoinMenu.amounts(9));
        assertEquals(List.of(10L, 50L, 100L), CoinMenu.amounts(249));
        assertEquals(6, CoinMenu.amounts(1_000_000).size());
    }
}
