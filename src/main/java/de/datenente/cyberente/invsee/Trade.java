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
package de.datenente.cyberente.invsee;

import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What a click does. The items never exist twice: the editor pays first, then the slot is replaced, then the editor
 * gets what was in it.
 *
 * @param after new item of the slot
 * @param paid what the editor puts in, null if nothing
 * @param gained what the editor takes out, null if nothing
 */
record Trade(
        @Nullable ItemStack after,
        @Nullable ItemStack paid,
        @Nullable ItemStack gained) {

    /**
     * A click on a slot, like in a chest.
     *
     * @param slotItem null if empty
     * @param cursor null if empty
     * @return null if the click does nothing
     */
    static @Nullable Trade click(ClickType type, @Nullable ItemStack slotItem, @Nullable ItemStack cursor) {
        return switch (type) {
            case LEFT -> cursor == null ? take(slotItem, false) : put(slotItem, cursor, cursor.getAmount());
            case RIGHT -> cursor == null ? take(slotItem, true) : put(slotItem, cursor, 1);
            case SHIFT_LEFT, SHIFT_RIGHT -> take(slotItem, false);
            default -> null;
        };
    }

    private static @Nullable Trade take(@Nullable ItemStack slotItem, boolean half) {
        if (slotItem == null) return null;
        int amount = slotItem.getAmount();
        int taken = half ? (amount + 1) / 2 : amount;
        ItemStack rest = taken == amount ? null : slotItem.asQuantity(amount - taken);
        return new Trade(rest, null, slotItem.asQuantity(taken));
    }

    /** Puts items into a slot, or swaps if something else is in it. */
    static @Nullable Trade put(@Nullable ItemStack slotItem, ItemStack item, int amount) {
        if (slotItem != null && !slotItem.isSimilar(item)) return new Trade(item.clone(), item.clone(), slotItem);
        int there = slotItem == null ? 0 : slotItem.getAmount();
        int moved = Math.min(amount, item.getMaxStackSize() - there);
        if (moved <= 0) return null;
        return new Trade(item.asQuantity(there + moved), item.asQuantity(moved), null);
    }

    /**
     * Slot for an item that comes with a shift click: first a stack with room, then a free slot.
     *
     * @param storage number of slots any item may go to
     * @return -1 if there is none
     */
    static int slotFor(@Nullable ItemStack[] contents, int storage, ItemStack item) {
        int free = -1;
        for (int slot = 0; slot < storage; slot++) {
            ItemStack there = contents[slot];
            if (there == null) {
                if (free < 0) free = slot;
            } else if (there.isSimilar(item) && there.getAmount() < there.getMaxStackSize()) {
                return slot;
            }
        }
        return free;
    }
}
