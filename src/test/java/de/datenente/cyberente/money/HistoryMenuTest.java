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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuAnswers;
import de.datenente.cyberente.menu.MenuPlace;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class HistoryMenuTest {

    private static final UUID ANNA = new UUID(0, 1);
    private static final UUID BEN = new UUID(0, 2);

    private final MoneyHistory history = mock(MoneyHistory.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final Menus menus = mock(Menus.class);
    private final Player player = mock(Player.class);
    private HistoryMenu menu;

    @BeforeEach
    void setUp() {
        Messages messages = Messages.bundled(Logger.getLogger(HistoryMenuTest.class.getName()));
        PlayerNames names = new PlayerNames(messages, id -> false, id -> Optional.empty());
        MoneySettings settings = new MoneySettings("Space Coins", 100, 10, 5, 30, false, 10);
        this.menu = new HistoryMenu(
                this.history,
                settings,
                new AccountAnswers(mock(AccountLookup.class), messages),
                names,
                new HistoryView(settings, new BookingTexts(names, messages), mock(PlayModes.class), messages),
                this.scheduler,
                this.menus,
                messages);
        doAnswer(call -> {
                    call.<Runnable>getArgument(1).run();
                    return null;
                })
                .when(this.scheduler)
                .runOn(any(), any(), any());
        when(this.player.getUniqueId()).thenReturn(ANNA);
        this.allow(CoinsCommand.PERMISSION, true);
        this.allow(CoinsCommand.OTHERS_PERMISSION, true);
        when(this.history.page(any(), anyInt(), anyInt())).thenAnswer(call -> {
            int part = call.getArgument(1);
            HistoryEntry entry =
                    new HistoryEntry(true, part, 5L, null, "daily", "space", null, Instant.now(), null, null);
            return CompletableFuture.completedFuture(new HistoryPage(List.of(entry), part, 2));
        });
    }

    private void allow(String permission, boolean allowed) {
        when(this.player.hasPermission(permission)).thenReturn(allowed);
    }

    private Menu shown() {
        ArgumentCaptor<Menu> menu = ArgumentCaptor.forClass(Menu.class);
        verify(this.menus, atLeastOnce()).show(eq(this.player), menu.capture());
        return menu.getValue();
    }

    private void click(int button) {
        this.shown().buttons().get(button).onClick().accept(this.player, MenuAnswers.NONE);
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    @Test
    void olderBookingsAreBehindTheLastButton() {
        this.menu.openOwn(this.player, new MenuPlace(), null);
        Menu newest = this.shown();
        assertEquals(2, newest.buttons().size());
        assertEquals("Ältere Buchungen", plain(newest.buttons().getLast().label()));
        this.click(1);
        verify(this.history).page(ANNA, 2, HistoryMenu.PART);
        Menu oldest = this.shown();
        assertEquals(1, oldest.buttons().size());
        assertNotNull(oldest.back());
        oldest.back().accept(this.player);
        assertEquals(2, this.shown().buttons().size());
    }

    @Test
    void aBookingHasDetails() {
        this.menu.openOwn(this.player, new MenuPlace(), null);
        this.click(0);
        List<Component> texts = this.shown().texts();
        assertEquals("Tägliche Belohnung", plain(texts.getFirst()));
        assertEquals(2, texts.size());
    }

    @Test
    void anOldMenuOfOthersNeedsThePermission() {
        this.menu.openOther(this.player, new Account(BEN, "Ben", 5), new MenuPlace());
        assertEquals("Space Coins: Verlauf von Ben", plain(this.shown().title()));
        this.allow(CoinsCommand.OTHERS_PERMISSION, false);
        this.click(0);
        this.click(1);
        verify(this.menus, times(1)).show(any(), any());
        this.menu.openOwn(this.player, new MenuPlace(), null);
        verify(this.menus, times(2)).show(any(), any());
        this.allow(CoinsCommand.PERMISSION, false);
        this.click(0);
        verify(this.menus, times(2)).show(any(), any());
        verify(this.menus, never()).back(any());
    }
}
