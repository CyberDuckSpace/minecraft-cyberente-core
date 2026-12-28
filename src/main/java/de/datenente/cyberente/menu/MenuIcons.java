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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

/** The small pictures in front of the texts of buttons. They come from the game, no resource pack is needed. */
final class MenuIcons {

    /** Which sprite shows an item, made by {@code scripts/menu_icons.py}. */
    private static final String FILE = "/menu-icons.txt";

    /** A name that a sprite outside of the atlases for items and blocks starts with. */
    private static final String GUI = "gui:";

    /** Bedrock cannot show sprites in forms. */
    private static final Map<Material, String> SYMBOLS = Map.ofEntries(
            Map.entry(Material.ARROW, "\u00AB"),
            Map.entry(Material.BARRIER, "\u2716"),
            Map.entry(Material.LIME_DYE, "\u2714"),
            Map.entry(Material.RED_DYE, "\u2716"),
            Map.entry(Material.GRAY_DYE, "\u25CB"),
            Map.entry(Material.LAVA_BUCKET, "\u2716"),
            Map.entry(Material.OAK_DOOR, "\u2302"),
            Map.entry(Material.ENDER_PEARL, "\u27A4"),
            Map.entry(Material.COMPASS, "\u27A4"),
            Map.entry(Material.CLOCK, "\u231A"),
            Map.entry(Material.SKELETON_SKULL, "\u2620"),
            Map.entry(Material.WHITE_BANNER, "\u2691"),
            Map.entry(Material.OAK_SIGN, "\u270E"),
            Map.entry(Material.WRITABLE_BOOK, "\u270E"),
            Map.entry(Material.COMPARATOR, "\u2699"),
            Map.entry(Material.COMMAND_BLOCK, "\u2699"),
            Map.entry(Material.GOAT_HORN, "\u266A"),
            Map.entry(Material.EMERALD, "\u2666"));

    private static final String OTHER_SYMBOL = "\u25AA";

    private static final Map<String, String> SPRITES = read();

    private MenuIcons() {}

    /** The text of a button with its picture in front. */
    static Component label(Material icon, Component label, boolean bedrock) {
        Component picture = bedrock ? Component.text(SYMBOLS.getOrDefault(icon, OTHER_SYMBOL)) : picture(icon);
        return picture == null ? label : Component.textOfChildren(picture, Component.space(), label);
    }

    /** @return null for an item the list does not know, for example of a newer version */
    static @Nullable Component picture(Material icon) {
        String sprite = sprite(icon);
        if (sprite == null) return null;
        String atlas = "items";
        if (sprite.startsWith(GUI)) {
            atlas = "gui";
            sprite = sprite.substring(GUI.length());
        } else if (sprite.startsWith("block/")) {
            atlas = "blocks";
        }
        // Pictures take the colour of the text
        return Component.object(ObjectContents.sprite(Key.key(atlas), Key.key(sprite)))
                .color(NamedTextColor.WHITE);
    }

    static @Nullable String sprite(Material icon) {
        return SPRITES.get(icon.getKey().getKey());
    }

    private static Map<String, String> read() {
        InputStream file = MenuIcons.class.getResourceAsStream(FILE);
        if (file == null) throw new IllegalStateException(FILE + " is missing in the jar");
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(file, StandardCharsets.UTF_8))) {
            return lines.lines()
                    .map(line -> line.split("=", 2))
                    .collect(Collectors.toMap(
                            parts -> parts[0], parts -> parts.length == 1 ? "item/" + parts[0] : parts[1]));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
