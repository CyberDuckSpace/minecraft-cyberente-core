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

import de.datenente.cyberente.preferences.Setting;
import java.util.Optional;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/**
 * What a player chose for his name, from his settings. On his thread.
 *
 * @param style null for the usual look
 * @param headColor of the name above the head; null for the one of the style
 * @param showsParty whether his party is marked beside the name
 */
record NameChoice(@Nullable NameStyle style, @Nullable NamedTextColor headColor, boolean showsParty) {

    static final NameChoice DEFAULT = new NameChoice(null, null, true);

    // Up to Core 4.3
    private static final NamespacedKey OLD_STYLE = new NamespacedKey("cyberente", "name_style");
    private static final NamespacedKey OLD_PARTY_HIDDEN = new NamespacedKey("cyberente", "name_party_hidden");

    /** The tags; not set for the usual look. */
    static final Setting<String> STYLE = Setting.text("name_style", "")
            .takenFrom(player ->
                    Optional.ofNullable(player.getPersistentDataContainer().get(OLD_STYLE, PersistentDataType.STRING)));

    /** The name of the color; not set for the one of the style. */
    static final Setting<String> HEAD_COLOR = Setting.text("name_head_color", "");

    static final Setting<Boolean> PARTY = Setting.flag("name_party", true)
            .takenFrom(player ->
                    player.getPersistentDataContainer().has(OLD_PARTY_HIDDEN) ? Optional.of(false) : Optional.empty());

    static NameChoice load(Player player) {
        // Checked again: the rules or the name may have changed since
        NameStyle style = STYLE.chosen(player)
                .map(NameStyle::new)
                .filter(saved -> saved.problem(player.getName()).isEmpty())
                .orElse(null);
        NamedTextColor headColor =
                HEAD_COLOR.chosen(player).map(NamedTextColor.NAMES::value).orElse(null);
        return new NameChoice(style, headColor, PARTY.of(player));
    }
}
