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

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuPlace;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** The bookings of a player as menu, newest first: {@code /coins history}. */
final class HistoryMenu {

    /** How many bookings are read at once. {@link Menus} turns their pages, older ones have a button at the end. */
    static final int PART = 200;

    private final MoneyHistory history;
    private final MoneySettings settings;
    private final AccountAnswers answers;
    private final PlayerNames names;
    private final HistoryView view;
    private final TaskScheduler scheduler;
    private final Menus menus;
    private final Messages messages;

    /**
     * @param name of the owner, null for the own bookings
     * @param back the menu before, null for none
     */
    private record Request(
            UUID owner, @Nullable Component name, @Nullable Consumer<Player> back) {}

    HistoryMenu(
            MoneyHistory history,
            MoneySettings settings,
            AccountAnswers answers,
            PlayerNames names,
            HistoryView view,
            TaskScheduler scheduler,
            Menus menus,
            Messages messages) {
        this.history = history;
        this.settings = settings;
        this.answers = answers;
        this.names = names;
        this.view = view;
        this.scheduler = scheduler;
        this.menus = menus;
        this.messages = messages;
    }

    /** @param back the menu before, null for none */
    void openOwn(Player player, MenuPlace place, @Nullable Consumer<Player> back) {
        this.load(player, new Request(player.getUniqueId(), null, back), 1, place);
    }

    /** From any thread. */
    void openOther(Player player, Account account, MenuPlace place) {
        Component name = this.names.of(account.player(), account.name());
        this.load(player, new Request(account.player(), name, null), 1, place);
    }

    /** @param part from 1, each with {@link #PART} bookings */
    private void load(Player player, Request request, int part, MenuPlace place) {
        this.answers.answer(
                player,
                this.history.page(request.owner(), part, PART),
                found -> this.scheduler.runOn(player, () -> this.show(player, request, found, place), null));
    }

    private void show(Player player, Request request, HistoryPage part, MenuPlace place) {
        if (!this.mayRead(player, request)) return;
        if (part.entries().isEmpty()) {
            if (request.name() == null) this.messages.send(player, "money.history.empty");
            else this.messages.send(player, "money.history.empty-other", request.name());
            return;
        }
        Instant now = Instant.now();
        Consumer<Player> again = clicker -> this.show(clicker, request, part, place);
        Menu.Builder menu =
                Menu.list(this.title(request)).oneColumn().searchable().place(place);
        for (HistoryEntry entry : part.entries()) {
            menu.button(MenuEntry.of(
                            this.view.shortRow(entry, now),
                            entry.incoming() ? Material.LIME_DYE : Material.RED_DYE,
                            clicker -> this.showDetails(clicker, request, entry, again))
                    .withHint(this.view.details(entry)));
        }
        if (part.number() < part.pages()) {
            Request older = new Request(request.owner(), request.name(), again);
            menu.button(MenuEntry.of(
                    this.messages.text("money.history.older"),
                    Material.WRITABLE_BOOK,
                    clicker -> this.load(clicker, older, part.number() + 1, new MenuPlace())));
        }
        if (request.back() != null) menu.back(request.back());
        this.menus.show(player, menu.build());
    }

    /** The same as in the hint, which Bedrock does not have. */
    private void showDetails(Player player, Request request, HistoryEntry entry, Consumer<Player> back) {
        if (!this.mayRead(player, request)) return;
        List<Component> texts = List.of(this.view.reason(entry), this.view.details(entry));
        this.menus.show(player, Menu.page(this.title(request), texts, List.of(), this.menus.back(back)));
    }

    private Component title(Request request) {
        String currency = this.settings.currency();
        if (request.name() == null) return this.messages.text("money.history.title", currency);
        return this.messages.text("money.history.title-other", currency, request.name());
    }

    /** Asked on every click: the menu may be older than the rights of the player. */
    private boolean mayRead(Player player, Request request) {
        boolean own = request.name() == null;
        if (!player.hasPermission(CoinsCommand.PERMISSION)) {
            this.messages.send(player, "common.no-permission");
            return false;
        }
        if (own || player.hasPermission(CoinsCommand.OTHERS_PERMISSION)) return true;
        this.messages.send(player, "money.own-only");
        return false;
    }
}
