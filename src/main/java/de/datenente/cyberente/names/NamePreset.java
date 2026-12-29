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
package de.datenente.cyberente.names;

import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

/** The ready styles in {@code /settings}, in display order. */
@Getter(AccessLevel.PACKAGE)
enum NamePreset {
    WHITE("names.preset.white", "<white>", Material.WHITE_DYE),
    RED("names.preset.red", "<red>", Material.RED_DYE),
    GOLD("names.preset.gold", "<gold>", Material.ORANGE_DYE),
    YELLOW("names.preset.yellow", "<yellow>", Material.YELLOW_DYE),
    GREEN("names.preset.green", "<green>", Material.LIME_DYE),
    DARK_GREEN("names.preset.dark-green", "<dark_green>", Material.GREEN_DYE),
    AQUA("names.preset.aqua", "<aqua>", Material.LIGHT_BLUE_DYE),
    DARK_AQUA("names.preset.dark-aqua", "<dark_aqua>", Material.CYAN_DYE),
    BLUE("names.preset.blue", "<blue>", Material.BLUE_DYE),
    PINK("names.preset.pink", "<light_purple>", Material.PINK_DYE),
    PURPLE("names.preset.purple", "<dark_purple>", Material.PURPLE_DYE),
    SUNSET("names.preset.sunset", "<gradient:#ff512f:#f9d423>", Material.BLAZE_POWDER),
    OCEAN("names.preset.ocean", "<gradient:#00e5ff:#69f0ae>", Material.HEART_OF_THE_SEA),
    CANDY("names.preset.candy", "<gradient:#ff6ec7:#8ec5fc>", Material.COOKIE),
    GALAXY("names.preset.galaxy", "<gradient:#b388ff:#40c4ff>", Material.AMETHYST_SHARD),
    RAINBOW("names.preset.rainbow", "<rainbow>", Material.NETHER_STAR);

    private final String messageKey;
    private final NameStyle style;
    private final Material icon;

    NamePreset(String messageKey, String tags, Material icon) {
        this.messageKey = messageKey;
        this.style = new NameStyle(tags);
        this.icon = icon;
    }

    /** Its only color; empty for gradients, which Minecraft does not have above the head. */
    Optional<NamedTextColor> color() {
        String tags = this.style.tags();
        return Optional.ofNullable(NamedTextColor.NAMES.value(tags.substring(1, tags.length() - 1)));
    }
}
