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
package de.datenente.cyberente.updater;

import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;

/** The words of {@code /update info <entry>} ({@link EntryInfo}); {@link EntryInfoMenu} has them with buttons. */
final class EntryInfoView {

    private static final String SEPARATOR = ", ";

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    private final Messages messages;

    EntryInfoView(Messages messages) {
        this.messages = messages;
    }

    /** Everything, for the console. */
    List<Component> lines(EntryInfo info) {
        List<Component> lines = new ArrayList<>();
        lines.add(new ChatList(this.messages).title(title(info)));
        lines.addAll(facts(info));
        lines.addAll(switches(info.settings().switches()));
        return lines;
    }

    Component title(EntryInfo info) {
        return this.messages.text("updater.info.header", info.settings().name());
    }

    /** Source, versions, notes, last check and backups. */
    List<Component> facts(EntryInfo info) {
        EntrySettings settings = info.settings();
        Instant lastCheck = info.lastCheck();
        List<Component> facts = new ArrayList<>();
        facts.add(this.messages.text(
                "updater.info.source", settings.source(), settings.group().section()));
        facts.add(this.messages.text("updater.info.versions", info.installed(), info.available(), text(info.state())));
        info.notes().forEach(note -> facts.add(text(note)));
        facts.add(
                lastCheck == null
                        ? this.messages.text("updater.info.never-checked")
                        : this.messages.text("updater.info.checked-at", TIME.format(lastCheck)));
        facts.add(backups(info));
        return facts;
    }

    private Component text(MessageLine line) {
        Object[] values = line.values().stream()
                .map(value -> value instanceof MessageLine nested ? text(nested) : value)
                .toArray();
        return this.messages.text(line.key(), values);
    }

    /** A heading and a line for each; empty without switches. */
    List<Component> switches(List<EntrySettings.Switch> switches) {
        if (switches.isEmpty()) return List.of();
        List<Component> lines = new ArrayList<>();
        lines.add(this.messages.text("updater.info.switches"));
        for (EntrySettings.Switch entry : switches) lines.add(line(entry));
        return lines;
    }

    private Component line(EntrySettings.Switch entry) {
        if (entry.on() != null) {
            return this.messages.text(entry.on() ? "updater.info.switch-on" : "updater.info.switch-off", entry.name());
        }
        if (entry.kinds().isEmpty()) return this.messages.text("updater.info.switch-list-none", entry.name());
        return this.messages.text("updater.info.switch-list", entry.name(), String.join(SEPARATOR, entry.kinds()));
    }

    /** Count and newest copy in the backup folder, with the retention. */
    private Component backups(EntryInfo info) {
        Duration retention = info.backupRetention();
        Component kept = retention.isPositive()
                ? this.messages.text("updater.info.retention", retention.toDays())
                : this.messages.text("updater.info.retention-never");
        Backups.Summary backups = info.backups();
        Instant newestTime = backups.newestTime();
        if (backups.count() == 0 || backups.newest() == null || newestTime == null) {
            return this.messages.text("updater.info.backups-none", kept);
        }
        return this.messages.text(
                "updater.info.backups", backups.count(), backups.newest(), TIME.format(newestTime), kept);
    }
}
