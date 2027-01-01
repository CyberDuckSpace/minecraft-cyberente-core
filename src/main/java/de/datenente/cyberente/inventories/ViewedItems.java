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
package de.datenente.cyberente.inventories;

import de.datenente.cyberente.modes.PlayMode;
import java.util.List;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Items as {@code /player} shows them.
 *
 * @param group world group of the items; for an ender chest the group the player carries
 * @param carried whether the player has these with him: this group, or this ender chest
 * @param groups all groups of the player, sorted
 * @param mode whose ender chest it is, null for an inventory
 * @param modes all modes in which the player has an ender chest, the main one first; empty for an inventory
 * @param contents own copy, null for empty slots
 * @param seen null while the player is online
 */
public record ViewedItems(
        ItemContainer container,
        String group,
        boolean carried,
        List<String> groups,
        @Nullable PlayMode mode,
        List<PlayMode> modes,
        @Nullable ItemStack[] contents,
        EditStore.@Nullable Seen seen) {

    /** Whether the items come from the game, not from the copy. */
    public boolean online() {
        return this.seen == null;
    }

    /** Result of a request: either items or the reason why there are none. */
    public sealed interface Answer {}

    public record Found(ViewedItems items) implements Answer {}

    public enum Missing implements Answer {
        /** The player was not here since the copies exist. */
        NO_COPY,
        /** Database down, or the player is just joining. */
        UNAVAILABLE,
        UNREADABLE
    }
}
