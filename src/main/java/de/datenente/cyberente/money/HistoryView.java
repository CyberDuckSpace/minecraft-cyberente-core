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
package de.datenente.cyberente.money;

import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.network.ServerNames;
import de.datenente.cyberente.utils.TimeFormat;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.kyori.adventure.text.Component;
import org.jspecify.annotations.Nullable;

/** The words of {@code /coins history}: lines for the console, buttons and details for the {@link HistoryMenu}. */
final class HistoryView {

    private static final String NO_BALANCE = "?";

    private final MoneySettings settings;
    private final BookingTexts texts;
    private final PlayModes modes;
    private final Messages messages;
    private final ChatList list;

    HistoryView(MoneySettings settings, BookingTexts texts, PlayModes modes, Messages messages) {
        this.settings = settings;
        this.texts = texts;
        this.modes = modes;
        this.messages = messages;
        this.list = new ChatList(messages);
    }

    /**
     * A page for the console: the exact values and the commands are in the text.
     *
     * @param title says whose bookings they are
     * @param command opens a page
     */
    List<Component> lines(Component title, HistoryPage page, IntFunction<String> command) {
        List<Component> lines = new ArrayList<>();
        lines.add(this.list.title(title));
        for (HistoryEntry entry : page.entries()) lines.add(exactRow(entry));
        if (page.pages() > 1) lines.add(this.list.typedPages(page.number(), page.pages(), command));
        return lines;
    }

    /** A short line for a menu, the rest is in the {@link #details}. */
    Component shortRow(HistoryEntry entry, Instant now) {
        String balance = entry.balance() == null ? NO_BALANCE : ShortNumbers.cut(entry.balance());
        String bank = entry.onBank() == null ? null : ShortNumbers.cut(entry.onBank());
        return row(entry, balance, bank, TimeFormat.ago(entry.created(), now));
    }

    Component details(HistoryEntry entry) {
        Component details = this.messages.text(
                "money.history.details",
                TimeFormat.dateTime(entry.created()),
                place(entry),
                this.settings.format(entry.amount()),
                entry.balance() == null ? NO_BALANCE : this.settings.formatBoth(entry.balance()));
        if (entry.onBank() == null) return details;
        return details.appendNewline()
                .append(this.messages.text("money.history.details-bank", this.settings.formatBoth(entry.onBank())));
    }

    /** What it was for, in words. */
    Component reason(HistoryEntry entry) {
        return this.texts.of(entry);
    }

    private Component exactRow(HistoryEntry entry) {
        String balance = entry.balance() == null ? NO_BALANCE : ShortNumbers.full(entry.balance());
        String bank = entry.onBank() == null ? null : ShortNumbers.full(entry.onBank());
        return row(entry, balance, bank, TimeFormat.dateTime(entry.created()));
    }

    private Component row(HistoryEntry entry, String balance, @Nullable String bank, String time) {
        return this.messages.text(
                "money.history.row",
                this.messages.text(
                        entry.incoming() ? "money.history.in" : "money.history.out",
                        ShortNumbers.exact(entry.amount())),
                this.texts.of(entry),
                afterwards(entry, balance, bank),
                time);
    }

    /** The server, with the mode unless it is the main one. */
    private String place(HistoryEntry entry) {
        String server = ServerNames.shown(entry.server());
        return entry.mode() == null ? server : server + " (" + this.modes.name(entry.mode()) + ")";
    }

    /** With a bank every server has its own money and every mode always has, so the balance belongs to one of them. */
    private Component afterwards(HistoryEntry entry, String balance, @Nullable String bank) {
        if (bank != null) return this.messages.text("money.history.after-bank", balance, place(entry), bank);
        if (this.settings.bank() || entry.mode() != null) {
            return this.messages.text("money.history.after-server", balance, place(entry));
        }
        return this.messages.text("money.history.after", balance);
    }
}
