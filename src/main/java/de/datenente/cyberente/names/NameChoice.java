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
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/**
 * What a player chose for his name. Saved with the player like his other settings, on his thread.
 *
 * @param style null for the usual look
 * @param showsParty whether his party is marked beside the name
 */
record NameChoice(@Nullable NameStyle style, boolean showsParty) {

    static final NameChoice DEFAULT = new NameChoice(null, true);

    private static final NamespacedKey STYLE = new NamespacedKey("cyberente", "name_style");
    private static final NamespacedKey PARTY_HIDDEN = new NamespacedKey("cyberente", "name_party_hidden");

    static NameChoice load(Player player) {
        PersistentDataContainer data = player.getPersistentDataContainer();
        // Checked again: the rules or the name may have changed since
        NameStyle style = Optional.ofNullable(data.get(STYLE, PersistentDataType.STRING))
                .map(NameStyle::new)
                .filter(saved -> saved.problem(player.getName()).isEmpty())
                .orElse(null);
        return new NameChoice(style, !data.has(PARTY_HIDDEN));
    }

    void save(Player player) {
        PersistentDataContainer data = player.getPersistentDataContainer();
        if (this.style == null) data.remove(STYLE);
        else data.set(STYLE, PersistentDataType.STRING, this.style.tags());
        if (this.showsParty) data.remove(PARTY_HIDDEN);
        else data.set(PARTY_HIDDEN, PersistentDataType.BOOLEAN, true);
    }
}
