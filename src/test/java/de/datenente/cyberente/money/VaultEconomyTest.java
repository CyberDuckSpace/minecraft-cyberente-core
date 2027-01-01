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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VaultEconomyTest {

    private static final UUID ANNA = new UUID(0, 1);

    private final MoneyService money = mock(MoneyService.class);
    private final OfflinePlayer anna = mock(OfflinePlayer.class);
    private final VaultEconomy vault =
            new VaultEconomy(this.money, new BlockingMoney(this.money, Duration.ofMillis(100)));

    @BeforeEach
    void answers() {
        when(this.anna.getUniqueId()).thenReturn(ANNA);
        when(this.money.isAvailable()).thenReturn(true);
        when(this.money.of(ANNA)).thenReturn(this.money);
        when(this.money.cached(ANNA)).thenReturn(Optional.of(new Balance(20, 1)));
    }

    private void answer(Booking.Status status, long balance) {
        when(this.money.book(any(), any()))
                .thenReturn(CompletableFuture.completedFuture(new Booking(status, new Balance(balance, 2), null)));
    }

    @Test
    void playersOnThisServerAreReadFromMemory() {
        assertEquals(20, this.vault.getBalance(this.anna));
        assertTrue(this.vault.has(this.anna, 20));
        assertFalse(this.vault.has(this.anna, 20.5));
        verify(this.money, never()).balance(any());
    }

    @Test
    void aWorldHasTheBalanceOfItsMode() {
        MoneyService lucky = mock(MoneyService.class);
        when(this.money.ofWorld("islands")).thenReturn(lucky);
        when(lucky.cached(ANNA)).thenReturn(Optional.of(new Balance(3, 1)));
        when(lucky.book(any(), any()))
                .thenReturn(
                        CompletableFuture.completedFuture(new Booking(Booking.Status.BOOKED, new Balance(1, 2), null)));
        assertEquals(3, this.vault.getBalance(this.anna, "islands"));
        assertFalse(this.vault.has(this.anna, "islands", 4));
        assertEquals(1, this.vault.withdrawPlayer(this.anna, "islands", 2).balance);
        assertEquals(20, this.vault.getBalance(this.anna));
        verify(this.money, never()).book(any(), any());
    }

    @Test
    void successMeansBooked() {
        answer(Booking.Status.BOOKED, 15);
        EconomyResponse response = this.vault.withdrawPlayer(this.anna, 5);
        assertTrue(response.transactionSuccess());
        assertEquals(5, response.amount);
        assertEquals(15, response.balance);
        answer(Booking.Status.NOT_ENOUGH, 20);
        assertFalse(this.vault.withdrawPlayer(this.anna, 21).transactionSuccess());
    }

    @Test
    void withoutADatabaseNothingIsPromised() {
        when(this.money.isAvailable()).thenReturn(false);
        EconomyResponse response = this.vault.depositPlayer(this.anna, 5);
        assertFalse(response.transactionSuccess());
        assertEquals(0, response.amount);
        assertFalse(this.vault.isEnabled());
        verify(this.money, never()).book(any(), any());
    }

    @Test
    void decimalsAreRefusedAndZeroIsFree() {
        assertFalse(this.vault.withdrawPlayer(this.anna, 2.5).transactionSuccess());
        assertFalse(this.vault.depositPlayer(this.anna, -1).transactionSuccess());
        assertTrue(this.vault.withdrawPlayer(this.anna, 0).transactionSuccess());
        verify(this.money, never()).book(any(), any());
        assertEquals(ResponseType.NOT_IMPLEMENTED, this.vault.bankBalance("x").type);
    }
}
