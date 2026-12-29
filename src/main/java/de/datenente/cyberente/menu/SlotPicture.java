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
package de.datenente.cyberente.menu;

import java.util.List;
import net.kyori.adventure.text.Component;

/**
 * A picture in a slot of an inventory that nobody can take out, see {@link SlotPictures}.
 *
 * @param slot in the inventory at the top
 */
public sealed interface SlotPicture {

    int slot();

    /**
     * The i in a corner that says what the inventory is for. No item can be put there.
     *
     * @param texts short; one or two lines
     */
    record Info(int slot, Component title, List<Component> texts) implements SlotPicture {

        public Info {
            texts = List.copyOf(texts);
        }
    }

    /**
     * What belongs into an empty slot, like in a smithing table. Only for slots that take something special. The picture
     * makes room for a real item and comes back when the slot is empty again.
     *
     * @param text what belongs here, for example "Helm"
     * @param icons shown one after the other; pale if the resource pack has a pale look for them
     */
    record Wanted(int slot, Component text, List<MenuIcon> icons) implements SlotPicture {

        public Wanted {
            icons = List.copyOf(icons);
            if (icons.isEmpty()) throw new IllegalArgumentException("No picture for slot " + slot);
        }

        /** @param round counts up */
        MenuIcon icon(int round) {
            return this.icons.get(Math.floorMod(round, this.icons.size()));
        }
    }
}
