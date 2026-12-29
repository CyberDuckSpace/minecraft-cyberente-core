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

/**
 * Where a player is in a list: its page and what he searched for. The core turns the pages. A menu that is shown again
 * after a click takes the place it had ({@link Menu.Builder#place}); a new one starts at the beginning. Only on the
 * thread of the player.
 */
public final class MenuPlace {

    /** From 0. */
    private int page;

    private String search = "";

    /**
     * To start further back, for example after {@code /update list 2}.
     *
     * @param page from 1; one that does not exist becomes the nearest
     */
    public static MenuPlace onPage(int page) {
        MenuPlace place = new MenuPlace();
        place.turnTo(Math.max(page, 1) - 1);
        return place;
    }

    int page() {
        return this.page;
    }

    String search() {
        return this.search;
    }

    void turnTo(int page) {
        this.page = page;
    }

    /** @param text empty for the whole list */
    void searchFor(String text) {
        this.search = text.strip();
        this.page = 0;
    }
}
