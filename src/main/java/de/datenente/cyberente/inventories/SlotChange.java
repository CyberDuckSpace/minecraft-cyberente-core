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

import java.util.Objects;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Changes one slot, given what it should hold. If something else is there by now, nothing is overwritten: added items go
 * to a free slot, items to remove stay. So an item may exist twice, but never gets lost.
 */
record SlotChange(
        int slot, @Nullable ItemStack before, @Nullable ItemStack after) {

    enum Result {
        APPLIED,
        SKIPPED,
        NO_ROOM
    }

    /** Whether the slot holds exactly what is expected. */
    boolean matches(@Nullable ItemStack[] contents) {
        return this.slot < contents.length && same(contents[this.slot], this.before);
    }

    /**
     * @param contents changed in place
     * @param storage the first slots, where added items may go
     */
    Result apply(@Nullable ItemStack[] contents, int storage) {
        if (this.matches(contents)) {
            contents[this.slot] = this.after;
            return Result.APPLIED;
        }
        ItemStack added = this.added();
        if (added == null) return Result.SKIPPED;
        for (int i = 0; i < Math.min(storage, contents.length); i++) {
            if (!ItemCodec.isEmpty(contents[i])) continue;
            contents[i] = added;
            return Result.APPLIED;
        }
        return Result.NO_ROOM;
    }

    /** What the change brings in, null if it only takes something away. */
    private @Nullable ItemStack added() {
        if (this.after == null) return null;
        if (this.before == null || !this.after.isSimilar(this.before)) return this.after;
        int more = this.after.getAmount() - this.before.getAmount();
        return more > 0 ? this.after.asQuantity(more) : null;
    }

    private static boolean same(@Nullable ItemStack a, @Nullable ItemStack b) {
        if (ItemCodec.isEmpty(a) || ItemCodec.isEmpty(b)) return ItemCodec.isEmpty(a) && ItemCodec.isEmpty(b);
        return Objects.equals(a, b);
    }
}
