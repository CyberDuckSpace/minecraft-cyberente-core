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

import de.datenente.cyberente.preferences.Setting;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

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
    /** In front of the id, where the style is saved. */
    private static final String SETTING = "menu_style/";

    public MenuArea {
        checkId(id);
        extras = List.copyOf(extras);
        Set<String> ids = new HashSet<>();
        for (ExtraStyle extra : extras) {
            if (extra.id().equals(ModStyle.ID))
                throw new IllegalArgumentException("The core has a style " + extra.id());
            if (!ids.add(extra.id())) throw new IllegalArgumentException("Two styles " + extra.id() + " in " + id);
        }
    }

    public MenuArea(String id, Component name, MenuIcon icon, ExtraStyle... extras) {
        this(id, name, icon, List.of(extras));
    }

    static void checkId(String id) {
        if (!ID.matcher(id).matches()) throw new IllegalArgumentException("Not an id: " + id);
    }

    /** What the player can choose here, besides the standard. The window of our mod is an {@link ExtraStyle}. */
    public List<AreaStyle> styles(Player player) {
        return Stream.of(List.of(ModStyle.STYLE), Arrays.asList(MenuStyle.values()), this.extras)
                .<AreaStyle>flatMap(List::stream)
                .filter(style -> style.isPossible(player))
                .toList();
    }

    /**
     * What the player chose for this area. Empty for the standard, and also if he cannot use his choice on this device
     * or nobody knows it any more. It stays saved, so it is back when it is possible again.
     */
    public Optional<AreaStyle> chosen(Player player) {
        String id = setting().chosen(player).orElse(null);
        return styles(player).stream().filter(style -> style.id().equals(id)).findFirst();
    }

    /** What counts for the player here: his choice, else the standard. To compare with an own {@link ExtraStyle}. */
    public AreaStyle styleOf(Player player) {
        return chosen(player).orElseGet(() -> MenuStyle.standardOf(player));
    }

    /** How a menu of this area looks. A style of the plugin says nothing about that, so then it is the standard. */
    AreaStyle menuStyleOf(Player player, MenuStyle usual) {
        return chosen(player)
                .filter(style -> style instanceof MenuStyle || style.equals(ModStyle.STYLE))
                .orElseGet(() -> MenuStyle.standardOf(player, usual));
    }

    /**
     * The id of the {@link AreaStyle}; not set for the standard. {@code MenuAreas#add} adds it to the settings of the
     * players.
     */
    public Setting<String> setting() {
        return Setting.text(SETTING + this.id, "");
    }
}
