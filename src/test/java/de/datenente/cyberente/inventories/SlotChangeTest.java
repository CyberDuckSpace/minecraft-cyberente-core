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

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.datenente.cyberente.inventories.SlotChange.Result;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class SlotChangeTest {

    final ItemStack sword = FakeItem.of("sword", 1);
    final ItemStack dirt = FakeItem.of("dirt", 3);

    @Test
    void theExpectedItemIsReplaced() {
        ItemStack[] contents = {this.sword, null};
        assertEquals(Result.APPLIED, new SlotChange(0, this.sword, this.dirt).apply(contents, 2));
        assertEquals(this.dirt, contents[0]);
        assertEquals(Result.APPLIED, new SlotChange(1, null, this.sword).apply(contents, 2));
        assertEquals(this.sword, contents[1]);
    }

    @Test
    void anAddedItemNeverOverwritesAnother() {
        ItemStack[] contents = {this.dirt, null};
        assertEquals(Result.APPLIED, new SlotChange(0, null, this.sword).apply(contents, 2));
        assertEquals(this.dirt, contents[0]);
        assertEquals(this.sword, contents[1]);
        assertEquals(Result.NO_ROOM, new SlotChange(0, null, this.sword).apply(contents, 2));
    }

    @Test
    void aMissingItemCannotBeTaken() {
        ItemStack[] contents = {this.dirt};
        assertEquals(Result.SKIPPED, new SlotChange(0, this.sword, null).apply(contents, 1));
        assertEquals(this.dirt, contents[0]);
    }

    /** Taking half of a stack must not add the rest a second time. */
    @Test
    void onlyTheDifferenceOfAStackCounts() {
        ItemStack five = FakeItem.of("iron", 5);
        ItemStack two = FakeItem.of("iron", 2);
        ItemStack[] contents = {this.dirt, null};
        assertEquals(Result.SKIPPED, new SlotChange(0, five, two).apply(contents, 2));
        assertEquals(Result.APPLIED, new SlotChange(0, two, five).apply(contents, 2));
        assertEquals("3 iron", FakeItem.text(contents[1]));
    }

    /** Armor slots are not free slots. */
    @Test
    void addedItemsStayInTheStorage() {
        ItemStack[] contents = {this.dirt, null};
        assertEquals(Result.NO_ROOM, new SlotChange(0, null, this.sword).apply(contents, 1));
    }
}
