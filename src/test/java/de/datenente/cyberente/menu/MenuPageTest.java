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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class MenuPageTest {

    private static final MenuEntry PARTY = button("Party").withHint(Component.text("Zusammen spielen"));
    private static final MenuEntry COINS = button("Geld als Item");

    private static MenuEntry button(String label) {
        return MenuEntry.of(Component.text(label, NamedTextColor.RED), Material.STONE, player -> {});
    }

    @Test
    void everyWordHasToBeThere() {
        List<MenuEntry> all = List.of(PARTY, COINS);
        assertEquals(List.of(COINS), MenuPage.matching(all, "item GELD"));
        assertEquals(List.of(PARTY), MenuPage.matching(all, "party spielen"));
        assertTrue(MenuPage.matching(all, "party geld").isEmpty());
        assertSame(all, MenuPage.matching(all, "  "));
    }

    @Test
    void theLastPageHasTheRest() {
        List<MenuEntry> all =
                IntStream.range(0, 30).mapToObj(i -> button("" + i)).toList();
        assertEquals(2, MenuPage.pages(all.size(), 28));
        assertEquals(28, MenuPage.part(all, 0, 28).size());
        assertEquals(all.subList(28, 30), MenuPage.part(all, 1, 28));
    }

    @Test
    void everyTextOfAPageCanBeChanged() {
        Component hint = Component.text("hint");
        MenuPage page = new MenuPage(
                Menu.Kind.LIST,
                hint,
                List.of(hint),
                List.of(),
                List.of(PARTY),
                List.of(COINS.withHint(hint).withChosen(true)),
                1,
                2,
                null,
                null,
                PARTY,
                COINS,
                1,
                false);
        Component other = Component.text("other");
        MenuPage changed = page.withTexts(text -> other);
        assertEquals(other, changed.title());
        assertEquals(List.of(other), changed.texts());
        assertEquals(other, changed.tabs().getFirst().label());
        assertEquals(
                COINS.withLabel(other).withHint(other).withChosen(true),
                changed.buttons().getFirst());
        assertNull(changed.previous());
        assertEquals(other, changed.next().label());
        assertEquals(other, changed.exit().label());
        assertNull(changed.exit().hint());
    }

    @Test
    void anEmptyListHasAPage() {
        assertEquals(1, MenuPage.pages(0, 28));
        assertTrue(MenuPage.part(List.of(), 0, 28).isEmpty());
    }

    @Test
    void aSearchStartsOnTheFirstPage() {
        MenuPlace place = new MenuPlace();
        place.turnTo(3);
        place.searchFor(" lobby ");
        assertEquals("lobby", place.search());
        assertEquals(0, place.page());
    }

    @Test
    void aMenuCanStartFurtherBack() {
        assertEquals(2, MenuPlace.onPage(3).page());
        assertEquals(0, MenuPlace.onPage(0).page());
        assertEquals(0, MenuPlace.onPage(Integer.MIN_VALUE).page());
    }
}
