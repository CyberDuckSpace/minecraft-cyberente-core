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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class MenuTest {

    private static final Component LABEL = Component.text("Label");

    @Test
    void cutsTextsThatAreTooLong() {
        assertEquals("abc", new MenuInput.Text("name", LABEL, "abcdef", 3).initial());
        assertEquals("", new MenuInput.Text("name", LABEL, 3).initial());
        assertThrows(IllegalArgumentException.class, () -> new MenuInput.Text("name", LABEL, 0));
    }

    @Test
    void startsWithSomethingToChoose() {
        List<MenuInput.Option> options = List.of(new MenuInput.Option("a", LABEL), new MenuInput.Option("b", LABEL));
        assertEquals("b", new MenuInput.Choice("size", LABEL, options, "b").initial());
        assertThrows(IllegalArgumentException.class, () -> new MenuInput.Choice("size", LABEL, options, "c"));
        assertThrows(IllegalArgumentException.class, () -> new MenuInput.Choice("size", LABEL, List.of(), "a"));
    }

    @Test
    void rangesContainTheirStart() {
        assertEquals(5f, new MenuInput.Range("amount", LABEL, 1, 5, 1, 5).initial());
        assertThrows(IllegalArgumentException.class, () -> new MenuInput.Range("amount", LABEL, 1, 5, 1, 6));
        assertThrows(IllegalArgumentException.class, () -> new MenuInput.Range("amount", LABEL, 5, 5, 1, 5));
        assertThrows(IllegalArgumentException.class, () -> new MenuInput.Range("amount", LABEL, 1, 5, 0, 1));
    }

    @Test
    void aPageHasOnlyAnExit() {
        MenuEntry close = MenuEntry.closing(LABEL);
        Menu page = Menu.page(LABEL, List.of(LABEL), List.of(), close);
        assertTrue(page.buttons().isEmpty());
        assertEquals(close, page.exit());
        assertTrue(close.onlyCloses());
        assertFalse(MenuEntry.of(LABEL, Material.STONE, player -> {}).onlyCloses());
    }

    @Test
    void onlyAFewTabsFit() {
        Menu.Builder menu = Menu.list(LABEL);
        for (int i = 0; i < Menu.MAX_TABS; i++) menu.tab(MenuEntry.closing(LABEL));
        assertEquals(Menu.MAX_TABS, menu.build().tabs().size());
        assertThrows(IllegalArgumentException.class, menu.tab(MenuEntry.closing(LABEL))::build);
    }

    @Test
    void whatIsChosenStaysTheSameButton() {
        MenuEntry entry = MenuEntry.closing(LABEL).withHint(LABEL).withChosen(true);
        assertTrue(entry.chosen());
        assertEquals(LABEL, entry.hint());
        assertFalse(entry.withChosen(false).chosen());
    }

    @Test
    void withoutButtonsAChestHasRoomForTheTextAndTheExit() {
        ChestLayout layout = ChestLayout.of(0);
        assertEquals(18, layout.size());
        assertEquals(8, ChestLayout.INFO);
        assertEquals(13, layout.exit());
    }
}
