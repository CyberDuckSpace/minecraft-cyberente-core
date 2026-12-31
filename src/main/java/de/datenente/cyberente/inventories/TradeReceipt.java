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

import de.datenente.cyberente.inventories.OwedItems.Owed;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The items of one running change belong to the editor, whatever happens; see {@link OwedItems}. */
public final class TradeReceipt {

    private final OwedItems items;
    private final Owed owed;
    /** Hands out what is owed to an online player. */
    private final Consumer<UUID> handOut;

    TradeReceipt(OwedItems items, Owed owed, Consumer<UUID> handOut) {
        this.items = items;
        this.owed = owed;
        this.handOut = handOut;
    }

    /** The editor gets nothing. */
    public void close() {
        this.items.done(this.owed);
    }

    /** The item is on the cursor now, which is not part of the player's file: owed until {@link #close}. */
    public void onCursor(ItemStack item) {
        this.items.reduce(this.owed, item);
    }

    /** Puts the item into the inventory. On the editor's thread. */
    public void give(Player editor, ItemStack item) {
        OwedItems.give(editor, item);
        editor.saveData();
        this.items.done(this.owed);
    }

    /** The editor has left or is dead: the item follows on the next join or respawn. From any thread. */
    public void giveLater(ItemStack item) {
        this.items.reduce(this.owed, item);
        this.items.leave(this.owed);
        // He may be back already
        this.handOut.accept(this.owed.player());
    }
}
