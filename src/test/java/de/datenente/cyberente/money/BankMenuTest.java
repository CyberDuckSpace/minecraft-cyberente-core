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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuAnswers;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** A player who changes the mode while the bank is open or still books. */
class BankMenuTest {

    private static final UUID ANNA = new UUID(0, 1);
    private static final PlayMode LUCKY = new PlayMode("lucky_block");
    private static final int WITHDRAW_ALL = 3;

    private final PlayModes modes = mock(PlayModes.class);
    private final Menus menus = mock(Menus.class);
    private final Player player = mock(Player.class);
    private final MoneyService main = purse(PlayMode.MAIN, 40);
    private final MoneyService lucky = purse(LUCKY, 7);
    private BankMenu menu;

    private static MoneyService purse(PlayMode mode, long balance) {
        MoneyService money = mock(MoneyService.class);
        MoneySettings settings = new MoneySettings("Coins", 100, 10, 5, 30, true, 10);
        when(money.mode()).thenReturn(mode);
        when(money.getSettings()).thenReturn(settings);
        when(money.format(anyLong())).thenAnswer(call -> settings.format(call.getArgument(0)));
        when(money.formatBoth(anyLong())).thenAnswer(call -> settings.formatBoth(call.getArgument(0)));
        when(money.balance(ANNA)).thenReturn(CompletableFuture.completedFuture(balance));
        when(money.onBank(ANNA)).thenReturn(CompletableFuture.completedFuture(500L));
        return money;
    }

    @BeforeEach
    void setUp() {
        TaskScheduler scheduler = mock(TaskScheduler.class);
        doAnswer(call -> {
                    call.<Runnable>getArgument(1).run();
                    return null;
                })
                .when(scheduler)
                .runOn(any(), any(), any());
        when(this.player.getUniqueId()).thenReturn(ANNA);
        when(this.modes.isSplit()).thenReturn(true);
        when(this.modes.name(PlayMode.MAIN)).thenReturn("Space");
        when(this.modes.name(LUCKY)).thenReturn("Lucky Block");
        Messages messages = Messages.bundled(Logger.getLogger(BankMenuTest.class.getName()));
        this.menu = new BankMenu(this.main, this.modes, scheduler, this.menus, mock(HistoryMenu.class), null, messages);
        isIn(this.main);
    }

    private void isIn(MoneyService money) {
        PlayMode mode = money.mode();
        when(this.main.of(this.player)).thenReturn(money);
        when(this.modes.of(this.player)).thenReturn(mode);
    }

    private static Booking booked() {
        return new Booking(Booking.Status.BOOKED, new Balance(0, 1), new Balance(1, 1));
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    private List<String> texts() {
        return shown().texts().stream().map(BankMenuTest::plain).toList();
    }

    private Menu shown() {
        ArgumentCaptor<Menu> menu = ArgumentCaptor.forClass(Menu.class);
        verify(this.menus, atLeastOnce()).show(eq(this.player), menu.capture());
        return menu.getValue();
    }

    @Test
    void saysOfWhichModeThePurseIs() {
        isIn(this.lucky);
        this.menu.open(this.player);
        assertEquals(List.of("Dabei in Lucky Block: 7 Coins", "Auf der Bank: 500 Coins"), texts());
    }

    @Test
    void whoChangesTheModeDuringABookingIsToldWhereTheMoneyIs() {
        CompletableFuture<Booking> answer = new CompletableFuture<>();
        when(this.main.fromBank(ANNA, 20)).thenReturn(answer);
        CompletableFuture<Component> text = this.menu.book(this.player, BankMenu.Move.WITHDRAW, 20);
        isIn(this.lucky);
        answer.complete(booked());
        assertEquals("\u2212 20 Coins abgehoben. Das gilt für die Tasche in Space.", plain(text.join()));
    }

    @Test
    void whoStaysIsNotToldMore() {
        when(this.main.toBank(ANNA, 20)).thenReturn(CompletableFuture.completedFuture(booked()));
        CompletableFuture<Component> text = this.menu.book(this.player, BankMenu.Move.DEPOSIT, 20);
        assertEquals("+ 20 Coins eingezahlt.", plain(text.join()));
    }

    @Test
    void everythingIsReadAndBookedInOneMode() {
        CompletableFuture<Long> balance = new CompletableFuture<>();
        when(this.main.balance(ANNA)).thenReturn(balance);
        when(this.main.toBank(ANNA, 40)).thenReturn(CompletableFuture.completedFuture(booked()));
        CompletableFuture<Component> text = this.menu.bookAll(this.player, BankMenu.Move.DEPOSIT);
        isIn(this.lucky);
        balance.complete(40L);
        text.join();
        verify(this.main).toBank(ANNA, 40);
        verify(this.lucky, never()).toBank(any(), anyLong());
    }

    @Test
    void anOpenMenuStaysWithItsMode() {
        this.menu.open(this.player);
        isIn(this.lucky);
        when(this.main.fromBank(ANNA, 500)).thenReturn(CompletableFuture.completedFuture(booked()));
        this.shown().buttons().get(WITHDRAW_ALL).onClick().accept(this.player, MenuAnswers.NONE);
        verify(this.main).fromBank(ANNA, 500);
        verify(this.lucky, never()).fromBank(any(), anyLong());
        assertEquals("Dabei in Space: 40 Coins", texts().get(1));
    }
}
