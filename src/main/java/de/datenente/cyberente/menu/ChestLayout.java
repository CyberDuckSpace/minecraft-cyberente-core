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

import java.util.ArrayList;
import java.util.List;

/** Where the buttons of a menu are in a chest: information on top, buttons centered below, the exit at the bottom. */
record ChestLayout(int size, int info, List<Integer> buttons, int exit) {

    static final int ROW = 9;
    static final int MIDDLE = ROW / 2;

    /** Rows for buttons; the first and the last row of the chest are for information and exit. */
    static final int BUTTON_ROWS = 4;

    /** With a border on both sides, as long as they fit. */
    static final int NARROW_ROW = 7;

    static final int MAX_BUTTONS = BUTTON_ROWS * ROW;

    static ChestLayout of(int count) {
        if (count < 1 || count > MAX_BUTTONS) throw new IllegalArgumentException("Buttons: " + count);
        int perRow = count <= BUTTON_ROWS * NARROW_ROW ? NARROW_ROW : ROW;
        int rows = Math.ceilDiv(count, perRow);
        List<Integer> slots = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            int inRow = Math.min(perRow, count - row * perRow);
            int first = (row + 1) * ROW + (ROW - inRow) / 2;
            for (int i = 0; i < inRow; i++) slots.add(first + i);
        }
        int size = (rows + 2) * ROW;
        return new ChestLayout(size, MIDDLE, List.copyOf(slots), size - ROW + MIDDLE);
    }
}
