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

import java.util.function.IntFunction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;

/**
 * How lists look in the chat, the same in all plugins: a title between two lines, a mark in front of what can be clicked,
 * and arrows to turn the pages.
 *
 * @param messages of any plugin, the texts are those of the core
 */
public record ChatList(Messages messages) {

    public Component title(Component title) {
        return this.messages.text("chat.title", title);
    }

    /** A line that does something when it is clicked. */
    public Component row(Component row) {
        return this.messages.text("chat.row", row);
    }

    /**
     * The last line of a list with pages.
     *
     * @param page from 1
     * @param command opens a page
     */
    public Component pages(int page, int pages, IntFunction<String> command) {
        return this.messages.text(
                "chat.pages",
                page > 1 ? turn("chat.previous", page - 1, command) : this.messages.text("chat.first"),
                page,
                pages,
                page < pages ? turn("chat.next", page + 1, command) : this.messages.text("chat.last"));
    }

    /** The same for chats without clicks, Bedrock and the console: the commands stand there to be typed. */
    public Component typedPages(int page, int pages, IntFunction<String> command) {
        return this.messages.text(
                "chat.pages",
                page > 1 ? typed(page - 1, command) : this.messages.text("chat.first"),
                page,
                pages,
                page < pages ? typed(page + 1, command) : this.messages.text("chat.last"));
    }

    private Component typed(int page, IntFunction<String> command) {
        return this.messages.text("chat.command", command.apply(page));
    }

    private Component turn(String key, int page, IntFunction<String> command) {
        return this.messages
                .text(key)
                .hoverEvent(HoverEvent.showText(this.messages.text("chat.turn", page)))
                .clickEvent(ClickEvent.runCommand(command.apply(page)));
    }
}
