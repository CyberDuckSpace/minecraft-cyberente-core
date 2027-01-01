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
import de.datenente.cyberente.menu.ModStyle;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.preferences.SettingStore;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The setting for the {@link MenuStyle} of all menus without a choice of their own. On the player's thread. */
final class MenuStyleSetting {

    private final SettingStore store;
    private final Menus menus;
    private final Messages messages;

    MenuStyleSetting(SettingStore store, Menus menus, Messages messages) {
        this.store = store;
        this.menus = menus;
        this.messages = messages;
    }

    PlayerSetting entry() {
        return new PlayerSetting(
                this.messages.text("settings.menus.label"),
                Material.ITEM_FRAME,
                this::value,
                player -> true,
                this::choose);
    }

    private Component value(Player player) {
        if (MenuStyle.setting().chosen(player).isPresent()) return name(MenuStyle.of(player));
        return ModStyle.isPossible(player) ? ModStyle.STYLE.name() : this.messages.text("settings.unset");
    }

    /** @param back shows the settings, also after a choice */
    void choose(Player player, Runnable back) {
        boolean isSet = MenuStyle.setting().chosen(player).isPresent();
        boolean hasMod = ModStyle.isPossible(player);
        MenuStyle current = MenuStyle.of(player);
        Menu.Builder menu = Menu.list(this.messages.text("settings.menus.label"))
                .text(this.messages.text(hasMod ? "settings.menus.standard-hint-mod" : "settings.menus.standard-hint"))
                .oneColumn()
                .back(clicker -> back.run());
        // The window of the mod is what its players have until they choose, so it stands for the standard
        MenuEntry first = hasMod
                ? MenuEntry.of(ModStyle.STYLE.name(), ModStyle.STYLE.icon(), clicker -> {
                    saveMod(clicker);
                    back.run();
                })
                : MenuEntry.of(
                        this.messages.text(
                                "settings.standard", name(MenuStyle.setting().standard())),
                        Material.PAPER,
                        clicker -> {
                            this.store.reset(clicker, MenuStyle.setting());
                            back.run();
                        });
        menu.button(first.withChosen(!isSet));
        for (MenuStyle style : MenuStyle.values()) {
            if (!style.isPossible(player)) continue;
            menu.button(MenuEntry.of(name(style), StyleLook.of(style).icon(), clicker -> {
                        save(clicker, style);
                        back.run();
                    })
                    .withChosen(isSet && style == current));
        }
        this.menus.show(player, menu.build());
    }

    /** @return false if the player cannot use it; he was told so */
    boolean save(Player player, MenuStyle style) {
        if (!style.isPossible(player)) {
            this.messages.send(player, "settings.menus.no-chat");
            return false;
        }
        this.store.choose(player, MenuStyle.setting(), style);
        this.messages.send(player, StyleLook.of(style).savedKey());
        return true;
    }

    /**
     * Back to the standard, which is the window of our mod for everyone who has it.
     *
     * @return false if he does not; he was told so
     */
    boolean saveMod(Player player) {
        if (!ModStyle.isPossible(player)) {
            this.messages.send(player, "settings.menus.no-mod");
            return false;
        }
        this.store.reset(player, MenuStyle.setting());
        this.messages.send(player, "settings.menus.saved-mod");
        return true;
    }

    private Component name(MenuStyle style) {
        return this.messages.text(StyleLook.of(style).nameKey());
    }
}
