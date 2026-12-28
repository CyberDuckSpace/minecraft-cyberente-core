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
package de.datenente.cyberente.messages;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class ChatListTest {

    private final ChatList list = new ChatList(Messages.bundled(Logger.getLogger(ChatListTest.class.getName())));

    @Test
    void titleAndRowsHaveTheirMarks() {
        assertEquals(
                "\u2500\u2500\u2500\u2500 Homes \u2500\u2500\u2500\u2500",
                plain(this.list.title(Component.text("Homes"))));
        assertEquals("\u203A Haus", plain(this.list.row(Component.text("Haus"))));
    }

    @Test
    void arrowsLeadOnlyToPagesThatExist() {
        assertEquals(List.of("/list 2"), commands(this.list.pages(1, 3, page -> "/list " + page)));
        assertEquals(List.of("/list 1", "/list 3"), commands(this.list.pages(2, 3, page -> "/list " + page)));
        assertEquals(List.of("/list 2"), commands(this.list.pages(3, 3, page -> "/list " + page)));
    }

    @Test
    void withoutClicksTheCommandsAreInTheText() {
        Component line = this.list.typedPages(2, 3, page -> "/list " + page);
        assertEquals("\u2500\u2500\u2500\u2500 /list 1 Seite 2/3 /list 3 \u2500\u2500\u2500\u2500", plain(line));
        assertEquals(List.of(), commands(line));
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    private static List<String> commands(Component text) {
        List<String> commands = new ArrayList<>();
        ClickEvent click = text.clickEvent();
        if (click != null && click.payload() instanceof ClickEvent.Payload.Text command) commands.add(command.value());
        text.children().forEach(child -> commands.addAll(commands(child)));
        return commands;
    }
}
