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

/**
 * Where everything of a menu is in a chest: tabs and the i on top, buttons centered below, the exit in the middle of the
 * last row with the way to the other pages beside it.
 */
record ChestLayout(int size, List<Integer> buttons) {

    static final int ROW = 9;

    private static final int MIDDLE = ROW / 2;

    /** Rows for buttons; the first and the last row of the chest are for everything else. */
    private static final int BUTTON_ROWS = 4;

    /** With a border on both sides, as long as they fit. */
    private static final int NARROW_ROW = 7;

    static final int MAX_BUTTONS = BUTTON_ROWS * ROW;

    /** The corner on the top right. */
    static final int INFO = ROW - 1;

    private static final int SEARCH = MIDDLE + 2;

    static ChestLayout of(int count) {
        if (count < 0 || count > MAX_BUTTONS) throw new IllegalArgumentException("Buttons: " + count);
        int perRow = count <= BUTTON_ROWS * NARROW_ROW ? NARROW_ROW : ROW;
        int rows = Math.ceilDiv(count, perRow);
        List<Integer> slots = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            int inRow = Math.min(perRow, count - row * perRow);
            int first = (row + 1) * ROW + (ROW - inRow) / 2;
            for (int i = 0; i < inRow; i++) slots.add(first + i);
        }
        return new ChestLayout((rows + 2) * ROW, List.copyOf(slots));
    }

    /** Pages have a border, a list that just fits into one chest needs none. */
    static int perPage(int count) {
        return count <= MAX_BUTTONS ? MAX_BUTTONS : BUTTON_ROWS * NARROW_ROW;
    }

    private int lastRow() {
        return this.size - ROW;
    }

    int exit() {
        return lastRow() + MIDDLE;
    }

    int previous() {
        return lastRow();
    }

    int search() {
        return lastRow() + SEARCH;
    }

    int next() {
        return this.size - 1;
    }
}
