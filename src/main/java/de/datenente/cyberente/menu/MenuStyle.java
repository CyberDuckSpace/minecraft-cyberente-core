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
package de.datenente.cyberente.menu;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** How a player sees the menus. Saved with the player, on his thread. */
public enum MenuStyle {
    /** A window with buttons, on Bedrock a form. */
    DIALOG,
    /** A chest with an item per button. Menus with text fields stay dialogs. */
    CHEST;

    private static final NamespacedKey KEY = new NamespacedKey("cyberente", "menu_style");

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> ids() {
        return Arrays.stream(values()).map(MenuStyle::id).toList();
    }

    public static Optional<MenuStyle> byId(String id) {
        return Arrays.stream(values())
                .filter(style -> style.id().equalsIgnoreCase(id))
                .findFirst();
    }

    public static MenuStyle of(Player player) {
        String id = player.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        return id == null ? DIALOG : byId(id).orElse(DIALOG);
    }

    public void save(Player player) {
        player.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id());
    }

    public MenuStyle other() {
        return this == DIALOG ? CHEST : DIALOG;
    }
}
