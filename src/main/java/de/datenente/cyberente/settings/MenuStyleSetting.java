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
package de.datenente.cyberente.settings;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The setting for the {@link MenuStyle} of all menus without a choice of their own. On the player's thread. */
final class MenuStyleSetting {

    private final Menus menus;
    private final Messages messages;

    MenuStyleSetting(Menus menus, Messages messages) {
        this.menus = menus;
        this.messages = messages;
    }

    PlayerSetting entry() {
        return new PlayerSetting(
                this.messages.text("settings.menus.label"),
                Material.ITEM_FRAME,
                player -> this.messages.text(StyleLook.of(MenuStyle.of(player)).nameKey()),
                player -> true,
                this::choose);
    }

    /** @param back shows the settings, also after a choice */
    void choose(Player player, Runnable back) {
        MenuStyle current = MenuStyle.of(player);
        Menu.Builder menu = Menu.list(this.messages.text("settings.menus.label"))
                .text(this.messages.text("settings.menus.standard-hint"))
                .oneColumn()
                .back(clicker -> back.run());
        for (MenuStyle style : MenuStyle.values()) {
            if (!style.isPossible(player)) continue;
            StyleLook look = StyleLook.of(style);
            menu.button(MenuEntry.of(this.messages.text(look.nameKey()), look.icon(), clicker -> {
                        save(clicker, style);
                        back.run();
                    })
                    .withChosen(style == current));
        }
        this.menus.show(player, menu.build());
    }

    /** @return false if the player cannot use it; he was told so */
    boolean save(Player player, MenuStyle style) {
        if (!style.isPossible(player)) {
            this.messages.send(player, "settings.menus.no-chat");
            return false;
        }
        style.save(player);
        this.messages.send(player, StyleLook.of(style).savedKey());
        return true;
    }
}
