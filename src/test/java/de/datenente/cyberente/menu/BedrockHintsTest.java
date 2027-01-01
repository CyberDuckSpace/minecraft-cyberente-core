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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class BedrockHintsTest {

    private static final Component TITLE = Component.text("Test");
    private static final Component MORE = Component.text("Mehr");
    private static final List<Component> TEXTS = List.of(Component.text("Info"));
    private static final String LONG =
            "So sehen dich andere im Chat. ".repeat(4).trim();

    private final AtomicReference<Component> opened = new AtomicReference<>();

    private static MenuEntry button(String label, String hint) {
        return MenuEntry.of(Component.text(label), Material.STONE, player -> {})
                .withHint(hint == null ? null : Component.text(hint));
    }

    private static MenuPage page(Menu.Kind kind, List<MenuInput> inputs, MenuEntry... buttons) {
        return new MenuPage(
                kind, TITLE, TEXTS, inputs, List.of(), List.of(buttons), 1, 1, null, null, null, null, 1, false);
    }

    private MenuPage readable(MenuPage page) {
        return BedrockHints.readable(page, MORE, (player, text) -> this.opened.set(text));
    }

    private static List<String> plain(List<Component> texts) {
        return texts.stream()
                .map(PlainTextComponentSerializer.plainText()::serialize)
                .toList();
    }

    @Test
    void onlyAShortHintIsOnItsButton() {
        assertTrue(BedrockHints.isOnButton(Component.text("x".repeat(90))));
        assertFalse(BedrockHints.isOnButton(Component.text("x".repeat(91))));
        assertFalse(BedrockHints.isOnButton(Component.text("a\nb")));
        assertFalse(BedrockHints.isOnButton(null));
    }

    @Test
    void aMenuWithShortHintsStaysTheSame() {
        MenuPage page = page(Menu.Kind.LIST, List.of(), button("Kurz", "Tipp"), button("Ohne", null));
        assertSame(page, readable(page));
    }

    @Test
    void aFewLongHintsAreInTheText() {
        MenuPage page =
                page(Menu.Kind.LIST, List.of(), button("Name", LONG), button("Kurz", "Tipp"), button("Liste", "a\nb"));
        MenuPage shown = readable(page);
        assertEquals(List.of("Info", "Name\n" + LONG, "Liste\na\nb"), plain(shown.texts()));
        assertEquals(page.buttons(), shown.buttons());
    }

    @Test
    void manyLongHintsHaveTheirOwnPage() {
        MenuPage page = page(Menu.Kind.LIST, List.of(), button("Eins", LONG), button("Zwei", LONG));
        MenuPage shown = readable(page);
        assertEquals(TEXTS, shown.texts());
        assertEquals(page.buttons(), shown.buttons().subList(0, 2));
        MenuEntry more = shown.buttons().getLast();
        assertEquals(MORE, more.label());
        assertNull(more.hint());

        more.click(mock(Player.class), mock(MenuAnswers.class));
        assertEquals(List.of("Eins\n" + LONG + "\n\nZwei\n" + LONG), plain(List.of(this.opened.get())));
    }

    /** Lines of their own count, also short ones: a list of switches is higher than it is long. */
    @Test
    void countsLines() {
        MenuPage page = page(
                Menu.Kind.LIST, List.of(), button("Gruppe", "An\n".repeat(9).trim()));
        assertEquals(2, readable(page).buttons().size());
    }

    @ParameterizedTest
    @EnumSource(
            value = Menu.Kind.class,
            names = {"QUESTION", "PAGE"})
    void noOtherButtonWhereItWouldBeInTheWay(Menu.Kind kind) {
        MenuEntry[] buttons = {button("Ja", LONG), button("Nein", LONG)};
        MenuPage shown = readable(page(kind, List.of(), buttons));
        assertEquals(List.of(buttons), shown.buttons());
        assertEquals(3, shown.texts().size());
    }

    @Test
    void inputsAreNotLost() {
        List<MenuInput> inputs = List.of(new MenuInput.Text("name", TITLE, 3));
        MenuPage shown = readable(page(Menu.Kind.LIST, inputs, button("Ja", LONG), button("Nein", LONG)));
        assertEquals(2, shown.buttons().size());
        assertEquals(inputs, shown.inputs());
        assertEquals(3, shown.texts().size());
    }
}
