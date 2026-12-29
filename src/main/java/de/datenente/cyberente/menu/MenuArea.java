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
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/**
 * Menus that belong together, for example those of the party. The player chooses in {@code /settings} how they look;
 * without a choice they look like all others (the standard, {@link MenuStyle#of}). {@code MenuAreas#add} puts an
 * area there, {@link Menus#in} shows its menus. Everything about a player runs on his thread.
 *
 * @param id saved with the player, so it never changes: lower case letters, digits, {@code -} and {@code _}
 * @param extras styles only this area has
 */
public record MenuArea(String id, Component name, MenuIcon icon, List<ExtraStyle> extras) {

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+");
    private static final String KEY = "menu_style/";

    public MenuArea {
        checkId(id);
        extras = List.copyOf(extras);
        Set<String> ids = new HashSet<>();
        for (ExtraStyle extra : extras) {
            if (!ids.add(extra.id())) throw new IllegalArgumentException("Two styles " + extra.id() + " in " + id);
        }
    }

    public MenuArea(String id, Component name, MenuIcon icon, ExtraStyle... extras) {
        this(id, name, icon, List.of(extras));
    }

    static void checkId(String id) {
        if (!ID.matcher(id).matches()) throw new IllegalArgumentException("Not an id: " + id);
    }

    /** What the player can choose here, besides the standard. */
    public List<AreaStyle> styles(Player player) {
        return Stream.<AreaStyle>concat(Arrays.stream(MenuStyle.values()), this.extras.stream())
                .filter(style -> style.isPossible(player))
                .toList();
    }

    /**
     * What the player chose for this area. Empty for the standard, and also if he cannot use his choice on this device
     * or nobody knows it any more. It stays saved, so it is back when it is possible again.
     */
    public Optional<AreaStyle> chosen(Player player) {
        String id = player.getPersistentDataContainer().get(key(), PersistentDataType.STRING);
        return styles(player).stream().filter(style -> style.id().equals(id)).findFirst();
    }

    /** What counts for the player here: his choice, else the standard. To compare with an own {@link ExtraStyle}. */
    public AreaStyle styleOf(Player player) {
        return chosen(player).orElseGet(() -> MenuStyle.of(player));
    }

    /** How a menu of this area looks. An extra style says nothing about that, so then it is the standard. */
    MenuStyle menuStyleOf(Player player, MenuStyle usual) {
        return chosen(player).orElse(null) instanceof MenuStyle style ? style : MenuStyle.of(player, usual);
    }

    public void choose(Player player, AreaStyle style) {
        player.getPersistentDataContainer().set(key(), PersistentDataType.STRING, style.id());
    }

    /** Back to the standard. */
    public void reset(Player player) {
        player.getPersistentDataContainer().remove(key());
    }

    private NamespacedKey key() {
        return new NamespacedKey("cyberente", KEY + this.id);
    }
}
