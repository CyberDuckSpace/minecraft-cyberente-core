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
package de.datenente.cyberente.whitelist;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The whitelist to click on: everybody on it, and to take somebody off. On the player's thread. */
final class WhitelistMenu {

    private final Menus menus;
    private final WhitelistView view;
    private final Messages messages;

    WhitelistMenu(Menus menus, WhitelistView view, Messages messages) {
        this.menus = menus;
        this.view = view;
        this.messages = messages;
    }

    /**
     * @param remove takes a player off the list; it checks the rights again
     * @param back shows this list again
     */
    void show(
            Player reader,
            boolean enabled,
            List<WhitelistRow> rows,
            BiConsumer<Player, Person> remove,
            Consumer<Player> back) {
        Menu.Builder menu = Menu.list(this.messages.text("whitelist.list.title"))
                .text(this.view.state(enabled, rows.size()))
                .searchable();
        for (WhitelistRow row : rows) {
            menu.button(MenuEntry.of(
                            this.messages.text(
                                    "whitelist.menu.player", row.player().name()),
                            Material.PLAYER_HEAD,
                            clicker -> this.ask(clicker, row, remove, back))
                    .withHint(this.view.origin(row)));
        }
        this.menus.show(reader, menu.build());
    }

    private void ask(Player reader, WhitelistRow row, BiConsumer<Player, Person> remove, Consumer<Player> back) {
        String name = row.player().name();
        this.menus.show(
                reader,
                Menu.question(
                        this.messages.text("whitelist.list.title"),
                        List.of(this.messages.text("whitelist.menu.question", name), this.view.origin(row)),
                        MenuEntry.of(
                                this.messages.text("whitelist.menu.remove"),
                                Material.LAVA_BUCKET,
                                clicker -> remove.accept(clicker, row.player())),
                        this.menus.back(back)));
    }
}
