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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** The other groups and ender chests of an online player, in memory. Used on the player's thread only. */
final class PlayerSlots {

    private final Map<String, Slot> slots = new HashMap<>();
    private boolean complete;

    Slot find(String group) {
        Slot slot = this.slots.get(group);
        if (slot != null) return slot;
        return this.complete ? new Slot.Empty(0) : new Slot.Unknown();
    }

    /** Newest known version of the group, 0 if none is known. */
    long version(String group) {
        return switch (this.slots.get(group)) {
            case Slot.Stored stored -> stored.version();
            case Slot.Empty empty -> empty.version();
            case null, default -> 0;
        };
    }

    /** World groups and ender chests with items. */
    Set<String> names() {
        return Set.copyOf(this.slots.keySet());
    }

    /** The player left a group with these items. */
    void left(InventoryWrite write) {
        this.slots.put(write.group(), new Slot.Stored(write.items(), write.version()));
    }

    /** Takes over what was loaded. Items the player left behind while it was loading are newer and stay. */
    void merge(Snapshot snapshot) {
        snapshot.slots().forEach((group, loaded) -> this.slots.merge(group, loaded, PlayerSlots::newer));
        this.complete |= snapshot.complete();
    }

    /** @param time when the items were emptied: older ones no longer count */
    void emptyUntil(long time) {
        this.slots.replaceAll((group, slot) -> slot.emptyUntil(time));
    }

    static Slot newer(Slot known, Slot loaded) {
        if (!(known instanceof Slot.Stored knownItems)) return loaded;
        if (!(loaded instanceof Slot.Stored loadedItems)) return known;
        return loadedItems.version() > knownItems.version() ? loaded : known;
    }
}
