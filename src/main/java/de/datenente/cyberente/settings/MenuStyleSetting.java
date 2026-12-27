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

import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The setting for the {@link MenuStyle}. On the player's thread. */
final class MenuStyleSetting {

    /** Texts and item of a style. */
    private record Look(String nameKey, String savedKey, Material icon) {}

    private final MenuDialogs dialogs;
    private final Messages messages;

    MenuStyleSetting(MenuDialogs dialogs, Messages messages) {
        this.dialogs = dialogs;
        this.messages = messages;
    }

    private static Look look(MenuStyle style) {
        return switch (style) {
            case DIALOG -> new Look("settings.menus.dialog", "settings.menus.saved-dialog", Material.PAINTING);
            case CHEST -> new Look("settings.menus.chest", "settings.menus.saved-chest", Material.CHEST);
            case CHAT -> new Look("settings.menus.chat", "settings.menus.saved-chat", Material.WRITABLE_BOOK);
        };
    }

    PlayerSetting entry() {
        return new PlayerSetting(
                this.messages.text("settings.menus.label"),
                Material.ITEM_FRAME,
                player -> this.messages.text(look(MenuStyle.of(player)).nameKey()),
                player -> true,
                this::choose);
    }

    /** @param back shows the settings, also after a choice */
    void choose(Player player, Runnable back) {
        MenuStyle current = MenuStyle.of(player);
        List<ActionButton> buttons = new ArrayList<>();
        for (MenuStyle style : MenuStyle.values()) {
            if (!style.isPossible(player)) continue;
            Look look = look(style);
            Component name = this.messages.text(look.nameKey());
            buttons.add(this.dialogs.button(
                    style == current ? this.messages.text("settings.chosen", name) : name,
                    look.icon(),
                    (clicker, view) -> {
                        save(clicker, style);
                        back.run();
                    }));
        }
        List<DialogBody> hint = List.of(DialogBody.plainMessage(this.messages.text("settings.menus.hint")));
        this.dialogs.showSubmenu(player, "settings.menus.label", hint, List.of(), buttons, 1, clicker -> back.run());
    }

    /** @return false if the player cannot use it; he was told so */
    boolean save(Player player, MenuStyle style) {
        if (!style.isPossible(player)) {
            this.messages.send(player, "settings.menus.no-chat");
            return false;
        }
        style.save(player);
        this.messages.send(player, look(style).savedKey());
        return true;
    }
}
