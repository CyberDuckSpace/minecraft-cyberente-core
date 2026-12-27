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

import de.datenente.cyberente.inventories.ItemContainer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Where the window shows which slot: armor and off hand in the first row, then the backpack, then the hotbar like in the
 * own inventory, the buttons in the last row. The ender chest takes the place of the backpack.
 */
final class Layout {

    static final int WINDOW_SIZE = 54;

    /** Slots of a player inventory that only hold one kind of item, with the key of their name. */
    static final Map<Integer, String> NAMED_SLOTS = Map.of(
            39, "invsee.slot.helmet",
            38, "invsee.slot.chestplate",
            37, "invsee.slot.leggings",
            36, "invsee.slot.boots",
            40, "invsee.slot.offhand");

    /** Buttons and their place in the window. */
    enum Button {
        INVENTORY(45),
        ENDER_CHEST(46),
        GROUP(48),
        INFO(49),
        LOG(51),
        CLOSE(53);

        private final int place;

        Button(int place) {
            this.place = place;
        }

        int place() {
            return this.place;
        }

        static @Nullable Button at(int place) {
            for (Button button : values()) {
                if (button.place == place) return button;
            }
            return null;
        }
    }

    private static final int ROW = 9;
    private static final int HOTBAR_PLACE = 36;
    private static final List<Integer> FIRST_ROW = List.of(39, 38, 37, 36);
    private static final int OFF_HAND = 40;
    private static final int OFF_HAND_PLACE = 5;

    private static final Map<ItemContainer, Layout> LAYOUTS =
            Map.of(ItemContainer.INVENTORY, inventory(), ItemContainer.ENDER_CHEST, enderChest());

    private final Map<Integer, Integer> slotsByPlace;

    private Layout(Map<Integer, Integer> slotsByPlace) {
        this.slotsByPlace = Map.copyOf(slotsByPlace);
    }

    static Layout of(ItemContainer container) {
        return LAYOUTS.get(container);
    }

    /** Slot of the shown inventory at a place of the window, null for frame and buttons. */
    @Nullable Integer slotAt(int place) {
        return this.slotsByPlace.get(place);
    }

    private static Layout inventory() {
        Map<Integer, Integer> slots = new HashMap<>();
        for (int i = 0; i < FIRST_ROW.size(); i++) slots.put(i, FIRST_ROW.get(i));
        slots.put(OFF_HAND_PLACE, OFF_HAND);
        // The backpack has the same numbers in the window
        for (int slot = ROW; slot < HOTBAR_PLACE; slot++) slots.put(slot, slot);
        for (int slot = 0; slot < ROW; slot++) slots.put(HOTBAR_PLACE + slot, slot);
        return new Layout(slots);
    }

    private static Layout enderChest() {
        Map<Integer, Integer> slots = new HashMap<>();
        for (int slot = 0; slot < ItemContainer.ENDER_CHEST.size(); slot++) slots.put(ROW + slot, slot);
        return new Layout(slots);
    }
}
