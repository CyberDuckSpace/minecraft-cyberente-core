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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.messages.Messages;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class EntryInfoViewTest {

    static final EntrySettings PLUGIN = new EntrySettings(
            "ViaVersion",
            "viaversion",
            EntrySettings.Group.PLUGINS,
            "modrinth viaversion",
            List.of(
                    EntrySettings.Switch.of("notify", true, EntrySettings.Toggle.NOTIFY),
                    EntrySettings.Switch.of("installMissing", false, EntrySettings.Toggle.INSTALL_MISSING),
                    EntrySettings.Switch.list("preReleases", List.of("beta"), EntrySettings.Toggle.PRE_RELEASES),
                    EntrySettings.Switch.of("requireChecksum", true, EntrySettings.Toggle.NONE)));

    static EntryInfo info() {
        return new EntryInfo(
                PLUGIN,
                "5.1.0",
                "5.2.0",
                MessageLine.of("updater.state.installable"),
                true,
                List.of(MessageLine.of(
                        "updater.pack.sha1", "1", "aa", "2", "bb", MessageLine.of("updater.pack.sha1-other-version"))),
                new Backups.Summary(2, "ViaVersion-5.0.0.jar", Instant.parse("2026-12-10T10:00:00Z")),
                Duration.ofDays(7),
                null);
    }

    static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void eachSwitchHasItsCommand() {
        List<EntrySettings.Switch> switches = PLUGIN.switches();
        assertEquals("update notify viaversion off", EntryInfoMenu.command(PLUGIN, switches.get(0), "off"));
        assertEquals("update installmissing viaversion on", EntryInfoMenu.command(PLUGIN, switches.get(1), "on"));
        assertTrue(EntryInfoMenu.hasCommand(switches.get(2)));
        assertFalse(EntryInfoMenu.hasCommand(switches.get(3)), "only in the file");
    }

    @Test
    void aKindOfPreReleasesIsAddedAndTakenAway() {
        assertEquals("beta,rc", EntryInfoMenu.flipped(List.of("beta"), "rc"));
        assertEquals("rc", EntryInfoMenu.flipped(List.of("beta", "rc"), "beta"));
        assertEquals("none", EntryInfoMenu.flipped(List.of("beta"), "beta"));
    }

    @Test
    void theConsoleReadsEverything() {
        EntryInfoView view = new EntryInfoView(Messages.bundled(Logger.getLogger("test")));
        String text = String.join(
                "\n", view.lines(info()).stream().map(EntryInfoViewTest::plain).toList());
        for (String part : List.of(
                "ViaVersion",
                "modrinth viaversion",
                "5.1.0",
                "5.2.0",
                "installierbar",
                "andere Version",
                "noch keine",
                "ViaVersion-5.0.0.jar",
                "7 Tage",
                "notify an",
                "installMissing aus",
                "preReleases beta",
                "requireChecksum an")) {
            assertTrue(text.contains(part), part + " is not in " + text);
        }
    }

    /** A menu shows those with a button only once. */
    @Test
    void withoutSwitchesThereIsNoHeading() {
        EntryInfoView view = new EntryInfoView(Messages.bundled(Logger.getLogger("test")));
        assertEquals(List.of(), view.switches(List.of()));
        assertEquals(5, view.facts(info()).size());
    }
}
