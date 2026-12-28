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
package de.datenente.cyberente.whitelist;

import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.TimeFormat;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;

/** A page of the whitelist in the chat. */
final class WhitelistView {

    private static final String COMMAND = "/cyberente whitelist ";

    private final boolean shared;
    private final Messages messages;
    private final ChatList list;

    /** @param shared whether all servers have one list */
    WhitelistView(boolean shared, Messages messages) {
        this.shared = shared;
        this.messages = messages;
        this.list = new ChatList(messages);
    }

    /** @param clicks false for Bedrock and the console: what is on hover stands in the line */
    List<Component> lines(WhitelistPage page, boolean clicks) {
        List<Component> lines = new ArrayList<>();
        lines.add(this.list.title(this.messages.text("whitelist.list.title")));
        lines.add(this.messages.text(
                "whitelist.list.state",
                this.messages.text(page.enabled() ? "common.on" : "common.off"),
                this.messages.text(this.shared ? "whitelist.list.shared" : "whitelist.list.own"),
                page.total()));
        if (page.rows().isEmpty()) lines.add(this.messages.text("whitelist.list.empty"));
        for (WhitelistRow row : page.rows()) lines.add(clicks ? clickRow(row) : plainRow(row));
        if (page.pages() > 1) {
            lines.add(
                    clicks
                            ? this.list.pages(page.number(), page.pages(), WhitelistView::open)
                            : this.list.typedPages(page.number(), page.pages(), WhitelistView::open));
        }
        return lines;
    }

    private static String open(int page) {
        return COMMAND + "list " + page;
    }

    private Component clickRow(WhitelistRow row) {
        String name = row.player().name();
        Component button = this.messages
                .text("whitelist.list.remove")
                .hoverEvent(HoverEvent.showText(this.messages.text("menu.chat.hover")))
                .clickEvent(ClickEvent.suggestCommand(COMMAND + "remove " + name));
        Component shown = Component.text(name).hoverEvent(HoverEvent.showText(origin(row)));
        return this.list.row(this.messages.text("whitelist.list.row", shown, button));
    }

    private Component plainRow(WhitelistRow row) {
        return this.messages.text("whitelist.list.row-plain", row.player().name(), origin(row));
    }

    private Component origin(WhitelistRow row) {
        String key = EntrySource.MINECRAFT.name().equals(row.source())
                ? "whitelist.list.from-minecraft"
                : "whitelist.list.added";
        return this.messages.text(key, TimeFormat.dateTime(row.added()), row.addedBy());
    }
}
