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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import de.datenente.cyberente.inventories.FakeItem;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class TradeTest {

    final ItemStack iron = FakeItem.of("iron", 5);

    /** Slot after the click, what the editor pays, what they get. */
    static String click(ClickType type, ItemStack slot, ItemStack cursor) {
        Trade trade = Trade.click(type, slot, cursor);
        assert trade != null;
        return FakeItem.text(trade.after()) + " | " + FakeItem.text(trade.paid()) + " | "
                + FakeItem.text(trade.gained());
    }

    @Test
    void taking() {
        assertEquals("- | - | 5 iron", click(ClickType.LEFT, this.iron, null));
        assertEquals("2 iron | - | 3 iron", click(ClickType.RIGHT, this.iron, null));
        assertEquals("- | - | 5 iron", click(ClickType.SHIFT_LEFT, this.iron, null));
        assertEquals("- | - | 1 iron", click(ClickType.RIGHT, FakeItem.of("iron", 1), null));
        assertNull(Trade.click(ClickType.LEFT, null, null));
    }

    @Test
    void putting() {
        assertEquals("5 iron | 5 iron | -", click(ClickType.LEFT, null, this.iron));
        assertEquals("1 iron | 1 iron | -", click(ClickType.RIGHT, null, this.iron));
        assertEquals("64 iron | 2 iron | -", click(ClickType.LEFT, FakeItem.of("iron", 62), this.iron));
        assertNull(Trade.click(ClickType.LEFT, FakeItem.of("iron", 64), this.iron));
    }

    @Test
    void differentItemsAreSwapped() {
        assertEquals("5 iron | 5 iron | 3 dirt", click(ClickType.LEFT, FakeItem.of("dirt", 3), this.iron));
        assertEquals("5 iron | 5 iron | 3 dirt", click(ClickType.RIGHT, FakeItem.of("dirt", 3), this.iron));
    }

    /** They would move items around without the trade. */
    @Test
    void otherClicksDoNothing() {
        for (ClickType type : new ClickType[] {
            ClickType.NUMBER_KEY,
            ClickType.DROP,
            ClickType.CONTROL_DROP,
            ClickType.DOUBLE_CLICK,
            ClickType.SWAP_OFFHAND,
            ClickType.MIDDLE,
            ClickType.CREATIVE
        }) {
            assertNull(Trade.click(type, this.iron, null), type.name());
        }
    }

    @Test
    void shiftClicksFillStacksFirst() {
        ItemStack[] contents = {FakeItem.of("iron", 64), null, FakeItem.of("iron", 63), null};
        assertEquals(2, Trade.slotFor(contents, 4, this.iron));
        assertEquals(1, Trade.slotFor(contents, 4, FakeItem.of("dirt", 1)));
        assertEquals(-1, Trade.slotFor(contents, 1, this.iron));
    }
}
