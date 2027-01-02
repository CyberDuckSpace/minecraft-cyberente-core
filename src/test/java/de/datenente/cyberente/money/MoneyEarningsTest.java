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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.invocation.InvocationOnMock;

class MoneyEarningsTest {

    private static final UUID ANNA = new UUID(0, 1);
    private static final Booking DONE = new Booking(Booking.Status.BOOKED, null, new Balance(1, 1));

    private final MoneyService money = mock(MoneyService.class);
    private final MoneyDatabase database = mock(MoneyDatabase.class);
    private final PocketMerge pockets = mock(PocketMerge.class);
    private final List<String> keys = new ArrayList<>();
    private final List<String> told = new ArrayList<>();
    /** 23:59 in Berlin. */
    private Instant now = Instant.parse("2026-12-26T22:59:00Z");

    private final InstantSource time = () -> this.now;
    private final Clock clock = this.time.withZone(ZoneId.of("Europe/Berlin"));

    @BeforeEach
    void answers() {
        when(this.money.isAvailable()).thenReturn(true);
        when(this.pockets.merge(any(UUID.class))).thenReturn(CompletableFuture.completedFuture(null));
        when(this.money.of(any(UUID.class))).thenReturn(this.money);
        when(this.money.open(any(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
        when(this.money.remember(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(this.money.deposit(any(), anyLong(), anyString(), anyString())).thenAnswer(this::booked);
    }

    /** The database knows the keys, whichever mode they are from. */
    private CompletableFuture<Booking> booked(InvocationOnMock call) {
        String key = call.getArgument(3);
        boolean isNew = !this.keys.contains(key);
        this.keys.add(key);
        Booking.Status status = isNew ? Booking.Status.BOOKED : Booking.Status.ALREADY_BOOKED;
        return CompletableFuture.completedFuture(new Booking(status, null, new Balance(1, 1)));
    }

    private MoneyEarnings earnings(MoneySettings settings) {
        when(this.money.getSettings()).thenReturn(settings);
        return new MoneyEarnings(
                this.money,
                this.database,
                this.pockets,
                "one",
                this.clock,
                (player, key, values) -> this.told.add(key));
    }

    @Test
    void startAndDayHaveFixedKeys() {
        MoneyEarnings earnings = earnings(new MoneySettings("Coins", 100, 10, 0, 30, false, 10));
        earnings.greet(ANNA, "Anna");
        earnings.greet(ANNA, "Anna");
        assertEquals(Set.of("start:" + ANNA, "daily:2026-12-26:" + ANNA), Set.copyOf(this.keys));
        assertEquals(List.of("money.earned.first", "money.earned.daily"), this.told);
    }

    @Test
    void withABankEveryServerPaysItself() {
        MoneyEarnings earnings = earnings(new MoneySettings("Coins", 100, 10, 0, 30, true, 10));
        earnings.greet(ANNA, "Anna");
        assertEquals(Set.of("start:one:" + ANNA, "daily:2026-12-26:one:" + ANNA), Set.copyOf(this.keys));
    }

    /** The player is in this mode from now on. */
    private MoneyService changeMode() {
        MoneyService purse = mock(MoneyService.class);
        when(purse.open(any(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
        when(purse.remember(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(purse.deposit(any(), anyLong(), anyString(), anyString())).thenAnswer(this::booked);
        when(this.money.of(ANNA)).thenReturn(purse);
        return purse;
    }

    @Test
    void allModesPayTogetherOnce() {
        MoneyEarnings earnings = earnings(new MoneySettings("Coins", 100, 10, 0, 30, true, 10));
        earnings.greet(ANNA, "Anna");
        MoneyService lucky = changeMode();
        earnings.greet(ANNA, "Anna");
        verify(lucky).open(ANNA, "Anna");
        verify(lucky).remember(ANNA);
        verify(lucky, never()).deposit(any(), anyLong(), anyString(), anyString());
        // After a restart nobody remembers it but the database
        earnings(new MoneySettings("Coins", 100, 10, 0, 30, true, 10)).greet(ANNA, "Anna");
        assertEquals(4, this.keys.size());
        assertEquals(Set.of("start:one:" + ANNA, "daily:2026-12-26:one:" + ANNA), Set.copyOf(this.keys));
        assertEquals(List.of("money.earned.first", "money.earned.daily"), this.told);
    }

    @Test
    void whatIsDueGoesIntoTheModeThePlayerIsIn() {
        MoneyEarnings earnings = earnings(new MoneySettings("Coins", 0, 10, 5, 30, true, 10));
        earnings.greet(ANNA, "Anna");
        MoneyService lucky = changeMode();
        CompletableFuture<List<UUID>> due = new CompletableFuture<>();
        when(this.database.addMinute(any(), anyInt())).thenReturn(due);
        when(lucky.payPlaytime(any(), anyInt())).thenReturn(CompletableFuture.completedFuture(Optional.of(DONE)));
        this.now = this.now.plus(Duration.ofMinutes(2));
        earnings.minute(Map.of(ANNA, "Anna"));
        verify(lucky).deposit(ANNA, 10, "daily", "daily:2026-12-27:one:" + ANNA);
        // Gone before the answer: it stays with the mode he was in
        when(this.money.of(ANNA)).thenReturn(this.money);
        due.complete(List.of(ANNA));
        verify(lucky).payPlaytime(any(), anyInt());
        verify(this.money, never()).payPlaytime(any(), anyInt());
    }

    @Test
    void theNextDayPaysAgainWithoutRejoining() {
        MoneyEarnings earnings = earnings(new MoneySettings("Coins", 0, 10, 0, 30, false, 10));
        earnings.greet(ANNA, "Anna");
        earnings.minute(Map.of(ANNA, "Anna"));
        assertEquals(1, this.keys.size());
        this.now = this.now.plus(Duration.ofMinutes(2));
        earnings.minute(Map.of());
        assertEquals(1, this.keys.size(), "AFK");
        earnings.minute(Map.of(ANNA, "Anna"));
        assertEquals("daily:2026-12-27:" + ANNA, this.keys.getLast());
        assertEquals(2, this.told.size());
    }

    @Test
    void amountsOfZeroSwitchOff() {
        MoneyEarnings earnings = earnings(new MoneySettings("Coins", 0, 0, 0, 30, false, 10));
        earnings.greet(ANNA, "Anna");
        earnings.minute(Map.of(ANNA, "Anna"));
        assertTrue(this.keys.isEmpty());
        verify(this.database, never()).addMinute(any(), anyInt());
    }

    @Test
    void playtimeCountsOnlyActivePlayers() {
        MoneyEarnings earnings = earnings(new MoneySettings("Coins", 0, 0, 5, 30, false, 10));
        when(this.database.addMinute(any(), anyInt())).thenReturn(CompletableFuture.completedFuture(List.of(ANNA)));
        when(this.money.payPlaytime(any(), anyInt()))
                .thenReturn(CompletableFuture.completedFuture(Optional.of(DONE)))
                .thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        earnings.minute(Map.of(ANNA, "Anna"));
        earnings.minute(Map.of(ANNA, "Anna"));
        verify(this.database, org.mockito.Mockito.times(2)).addMinute(Set.of(ANNA), 30);
        assertEquals(List.of("money.earned.playtime"), this.told);
    }

    @Test
    void nothingHappensWithoutADatabase() {
        MoneyEarnings earnings = earnings(new MoneySettings("Coins", 100, 10, 5, 30, false, 10));
        when(this.money.isAvailable()).thenReturn(false);
        earnings.minute(Map.of(ANNA, "Anna"));
        verify(this.database, never()).addMinute(any(), anyInt());
        assertTrue(this.keys.isEmpty());
    }
}
