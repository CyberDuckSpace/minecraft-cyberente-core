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
import java.util.concurrent.CopyOnWriteArrayList;

/** The areas a player can choose a style for in {@code /settings}. Plugins add theirs while they are being enabled. */
public final class MenuAreas {

    private final List<MenuArea> areas = new CopyOnWriteArrayList<>();

    /** @return the same area, for {@link Menus#in} */
    public MenuArea add(MenuArea area) {
        if (this.areas.stream().anyMatch(other -> other.id().equals(area.id()))) {
            throw new IllegalArgumentException("There already is an area " + area.id());
        }
        this.areas.add(area);
        return area;
    }

    /**
     * For an area several plugins have menus of, for example trade: the first one adds it, the others get the same.
     */
    public MenuArea share(MenuArea area) {
        return this.areas.stream()
                .filter(other -> other.id().equals(area.id()))
                .findFirst()
                .orElseGet(() -> add(area));
    }

    /** In the order they were added. */
    public List<MenuArea> all() {
        return List.copyOf(this.areas);
    }
}
