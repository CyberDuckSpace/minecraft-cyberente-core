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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

class ModMenuTest {

    private final ModMenu page = ModMessagesTest.page();
    private final MenuEntry save = this.page.button(0).orElseThrow();

    private boolean takes(String key, Object value) {
        Map<String, Object> values = new HashMap<>(Map.of("name", "Mond", "size", "small", "amount", 2.0));
        if (value == null) values.remove(key);
        else values.put(key, value);
        return this.page
                .answers(this.save, new ModAnswer(8, ModAnswer.Kind.CLICK, 0, values))
                .isPresent();
    }

    @Test
    void takesOnlyWhatFitsTheInputs() {
        assertTrue(takes("name", ""));
        assertTrue(takes("name", "x".repeat(16)));
        assertFalse(takes("name", "x".repeat(17)));
        assertFalse(takes("name", "a\nb"));
        assertFalse(takes("name", 5.0));
        assertFalse(takes("name", null));
        assertFalse(takes("size", "huge"));
        assertTrue(takes("amount", 64.0));
        assertFalse(takes("amount", 65.0));
        assertFalse(takes("amount", 0.0));
        assertFalse(takes("amount", "2"));
        assertFalse(takes("other", "x"));
    }

    @Test
    void onlyButtonsThatAreThereCanBeClicked() {
        ModMenu list = ModMessagesTest.list();
        assertEquals(8, list.buttons().size());
        assertTrue(list.button(2).isPresent());
        assertTrue(list.button(3).isEmpty(), "locked");
        assertTrue(list.button(-1).isEmpty());
        assertTrue(list.button(8).isEmpty());
    }

    @Test
    void theSearchOnlyTakesItsOwnField() {
        ModMenu list = ModMessagesTest.list();
        MenuEntry search = list.button(7).orElseThrow();
        ModAnswer answer = new ModAnswer(7, ModAnswer.Kind.CLICK, 7, Map.of("search", "ufo"));
        assertEquals(
                "ufo", list.answers(search, answer).orElseThrow().text("search").orElseThrow());
        assertTrue(list.answers(list.button(2).orElseThrow(), answer).isEmpty());
    }

    @Test
    void aWindowThatStaysOnlyClosesWithItsExit() {
        ModMenu list = ModMessagesTest.list();
        assertFalse(list.closesAfter(list.button(2).orElseThrow()));
        assertTrue(list.closesAfter(list.page().exit()));
        assertTrue(this.page.closesAfter(this.save));
    }

    @Test
    void moreTextThanAnAnswerHoldsIsForADialog() {
        assertTrue(this.page.isAnswerable());
        MenuInput book = new MenuInput.Text("book", Component.text("Buch"), 5000);
        MenuPage old = this.page.page();
        MenuPage big = new MenuPage(
                old.kind(),
                old.title(),
                List.of(),
                List.of(book),
                List.of(),
                List.of(),
                1,
                1,
                null,
                null,
                null,
                old.exit(),
                1,
                false);
        assertFalse(new ModMenu(big, null).isAnswerable());
    }
}
