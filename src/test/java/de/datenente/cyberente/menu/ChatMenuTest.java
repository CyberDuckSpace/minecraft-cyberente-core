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
import static org.mockito.Mockito.mock;

import de.datenente.cyberente.menu.MenuIcons.Viewer;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

class ChatMenuTest {

    private final ChatMenu menu =
            new ChatMenu(mock(TaskScheduler.class), Messages.bundled(Logger.getLogger(ChatMenuTest.class.getName())));

    private static MenuEntry entry(String label) {
        return MenuEntry.of(Component.text(label), Material.PAPER, player -> {});
    }

    private static MenuPage page(
            List<Component> texts, List<MenuEntry> buttons, @Nullable MenuEntry next, @Nullable MenuEntry exit) {
        return new MenuPage(
                Menu.Kind.LIST,
                Component.text("Shop"),
                texts,
                List.of(),
                List.of(),
                buttons,
                1,
                1,
                null,
                null,
                next,
                exit,
                1,
                false);
    }

    private static long clickable(Component text) {
        long own = text.clickEvent() == null ? 0 : 1;
        return own + text.children().stream().mapToLong(ChatMenuTest::clickable).sum();
    }

    @Test
    void hasALinePerPart() {
        Component text = this.menu.text(
                page(
                        List.of(Component.text("Info")),
                        List.of(entry("Kaufen"), entry("Verkaufen")),
                        entry("Weiter"),
                        entry("Zurück")),
                Viewer.JAVA);
        assertEquals(
                "\n\u2500\u2500\u2500\u2500 Shop \u2500\u2500\u2500\u2500\nInfo\n\u203A [item/paper@items] Kaufen\n\u203A [item/paper@items] Verkaufen\n[Weiter]\n\u203A Zurück",
                PlainTextComponentSerializer.plainText().serialize(text));
        assertEquals(4, clickable(text));
    }

    @Test
    void onlyButtonsAreClickable() {
        Component text = this.menu.text(
                page(List.of(), List.of(entry("Kaufen")), null, MenuEntry.closing(Component.text("Schließen"))),
                Viewer.JAVA);
        assertNull(text.clickEvent());
        assertEquals(1, clickable(text));
    }
}
