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

import de.datenente.cyberente.platform.BedrockPlayers;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.jetbrains.annotations.Nullable;

/** The small pictures in front of the texts of buttons. Those of the game need no resource pack, those of
 * our items do. */
final class MenuIcons {

    /** Which sprite shows an item, made by {@code scripts/menu_icons.py}. */
    private static final String FILE = "/menu-icons.txt";

    /** A name that a sprite outside of the atlases for items and blocks starts with. */
    private static final String GUI = "gui:";

    /** Our items the resource pack has a flat picture of, made by its {@code scripts/generate_menu_pictures.py}. */
    private static final String OWN_FILE = "/own-menu-icons.txt";

    private static final String OWN_PICTURES = "item/menu/";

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

    /** Their symbols say what a button does. In front of an item for sale they would say back, on or off, too. */
    private static final Set<Material> SIGNS = Set.of(
            Material.ARROW,
            Material.BARRIER,
            Material.LIME_DYE,
            Material.RED_DYE,
            Material.GRAY_DYE,
            Material.LAVA_BUCKET);

    private static final String OTHER_SYMBOL = "\u25AA";

    private static final Map<String, String> SPRITES = read();

    private static final Set<String> OWN = Set.copyOf(lines(OWN_FILE));

    private MenuIcons() {}

    /** Who sees the pictures. */
    enum Viewer {
        /** Without our resource pack: our items look like those of the game. */
        JAVA,
        JAVA_WITH_PACK,
        BEDROCK;

        static Viewer of(Player player) {
            if (BedrockPlayers.hasBedrockClient(player)) return BEDROCK;
            return player.getResourcePackStatus() == Status.SUCCESSFULLY_LOADED ? JAVA_WITH_PACK : JAVA;
        }
    }

    /** The text of a button with its picture in front. */
    static Component label(MenuIcon icon, Component label, Viewer viewer) {
        Component picture = switch (viewer) {
            case BEDROCK -> Component.text(symbol(icon));
            case JAVA -> picture(icon.type());
            case JAVA_WITH_PACK -> {
                String look = icon.look();
                yield hasOwn(look) ? own(look) : picture(icon.type());
            }
        };
        return picture == null ? label : Component.textOfChildren(picture, Component.space(), label);
    }

    private static String symbol(MenuIcon icon) {
        if (icon.like() != null && SIGNS.contains(icon.type())) return OTHER_SYMBOL;
        return SYMBOLS.getOrDefault(icon.type(), OTHER_SYMBOL);
    }

    /** The same, but a button without an item of its own has no picture. */
    static Component drawn(MenuIcon icon, Component label, Viewer viewer) {
        return icon.type() == MenuEntry.DEFAULT_ICON && icon.like() == null ? label : label(icon, label, viewer);
    }

    static boolean hasOwn(@Nullable String look) {
        return look != null && OWN.contains(look);
    }

    private static Component own(String look) {
        return picture("items", Key.key("cyberente", OWN_PICTURES + look));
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
        return picture(atlas, Key.key(sprite));
    }

    private static Component picture(String atlas, Key sprite) {
        // Pictures take the colour of the text
        return Component.object(ObjectContents.sprite(Key.key(atlas), sprite)).color(NamedTextColor.WHITE);
    }

    static @Nullable String sprite(Material icon) {
        return SPRITES.get(icon.getKey().getKey());
    }

    private static Map<String, String> read() {
        return lines(FILE).stream()
                .map(line -> line.split("=", 2))
                .collect(Collectors.toMap(
                        parts -> parts[0], parts -> parts.length == 1 ? "item/" + parts[0] : parts[1]));
    }

    private static List<String> lines(String name) {
        InputStream file = MenuIcons.class.getResourceAsStream(name);
        if (file == null) throw new IllegalStateException(name + " is missing in the jar");
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(file, StandardCharsets.UTF_8))) {
            return lines.lines().toList();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
