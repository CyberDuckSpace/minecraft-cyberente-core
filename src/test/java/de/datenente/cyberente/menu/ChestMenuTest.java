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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.money.MoneySettings;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class ChestMenuTest {

    @Test
    void centersFewButtons() {
        ChestLayout layout = ChestLayout.of(3);
        assertEquals(27, layout.size());
        assertEquals(List.of(12, 13, 14), layout.buttons());
        assertEquals(22, layout.exit());
    }

    @Test
    void everyCountFitsWithoutOverlap() {
        for (int count = 1; count <= ChestLayout.MAX_BUTTONS; count++) {
            ChestLayout layout = ChestLayout.of(count);
            Set<Integer> slots = new HashSet<>(layout.buttons());
            for (int tab = 0; tab < Menu.MAX_TABS; tab++) slots.add(tab);
            slots.addAll(List.of(ChestLayout.INFO, layout.previous(), layout.search(), layout.exit(), layout.next()));
            assertEquals(count + Menu.MAX_TABS + 5, slots.size());
            assertTrue(layout.size() <= 54);
            assertTrue(slots.stream().allMatch(slot -> slot >= 0 && slot < layout.size()));
        }
        assertThrows(IllegalArgumentException.class, () -> ChestLayout.of(ChestLayout.MAX_BUTTONS + 1));
    }

    @Test
    void whatFitsIntoOneChestHasNoPages() {
        assertEquals(1, MenuPage.pages(36, ChestLayout.perPage(36)));
        assertEquals(2, MenuPage.pages(37, ChestLayout.perPage(37)));
    }

    @Test
    void wrapsLongTexts() {
        List<String> lines = ChestMenu.wrap("word ".repeat(30).strip() + "\nend");
        assertTrue(lines.stream().allMatch(line -> line.length() <= ChestMenu.LINE_LENGTH));
        assertEquals("end", lines.getLast());
        assertEquals("word ".repeat(30) + "end", String.join(" ", lines));
    }

    @Test
    void aWrappedTextKeepsItsCoin() {
        Component text = Component.text("Du hast ")
                .append(new MoneySettings(MoneySettings.SPACE_COINS, 0, 0, 0, 1, false, 10).text(5))
                .append(Component.text(". Das Item kannst du weitergeben oder aufheben, Rechtsklick zahlt es ein."));
        List<Component> lines = ChestMenu.lines(text);
        assertEquals(2, lines.size());
        assertTrue(GsonComponentSerializer.gson().serialize(lines.getFirst()).contains("cyberente.coin"));
        assertTrue(PlainTextComponentSerializer.plainText()
                .serialize(lines.getFirst())
                .startsWith("Du hast 5 Space Coins. Das Item"));
        assertEquals(NamedTextColor.GRAY, lines.getFirst().color());
    }
}
