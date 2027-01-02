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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.names.PlayerNames;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class HistoryViewTest {

    private static final UUID BEN = new UUID(0, 2);
    private static final Instant CREATED = Instant.parse("2026-12-28T17:05:00Z");
    private static final Instant NOW = CREATED.plus(Duration.ofHours(3));

    private final Messages messages = Messages.bundled(Logger.getLogger(HistoryViewTest.class.getName()));
    private final BookingTexts texts = new BookingTexts(
            new PlayerNames(this.messages, player -> false, player -> Optional.empty()), this.messages);

    // region Reasons
    @Test
    void knownReasonsAreGerman() {
        assertEquals("Startgeld", in("start"));
        assertEquals("Belohnung f\u00FCr Missionen", in("space missions"));
        assertEquals("Einkauf im Shop", out("space shop"));
        assertEquals("Verkauf im Shop", in("space sell"));
        assertEquals("Einkauf im Flaggenladen", out("space flag_shop"));
        assertEquals("Fahrzeug lackiert", out("space town_paint"));
        assertEquals("Mehr Platz in der Stationstruhe", out("space station chest"));
        assertEquals("Einsatz f\u00FCr ein Rennen", out("Race stake"));
        assertEquals("Einsatz zur\u00FCck, Rennen abgesagt", in("Race cancelled"));
        assertEquals("Rennen gewonnen", in("Race won"));
        assertEquals("Einsatz f\u00FCr eine Runde", out("Round stake"));
        assertEquals("Einsatz zur\u00FCck, Runde abgesagt", in("Round cancelled"));
        assertEquals("Runde gewonnen", in("Round won"));
        assertEquals("Als Item abgehoben", out("coin withdraw"));
        assertEquals("Von Admin gutgeschrieben", in("add by Admin"));
        assertEquals("Von der Konsole abgezogen", out("remove by CONSOLE"));
        assertEquals("Zur\u00FCckgebucht: Shop oder anderes Plugin", in("undo:vault"));
    }

    @Test
    void paymentsNameTheOther() {
        assertEquals("Von Ben bekommen", reason(entry(true, "pay", BEN, "Ben")));
        assertEquals("An Ben gegeben", reason(entry(false, "pay", BEN, "Ben")));
        assertEquals("An einem unbekannten Spieler gegeben", reason(entry(false, "pay", BEN, null)));
        assertEquals("trade, von Ben", reason(entry(true, "trade", BEN, "Ben")));
    }

    @Test
    void unknownReasonsStayPlainText() {
        assertEquals("quest dragon", in("quest dragon"));
        assertEquals("Sonstiges", in("  "));
        String evil = "<click:run_command:'/op me'><red>x</red>";
        assertEquals(evil, in(evil));
        assertEquals("Von " + evil + " gutgeschrieben", in("add by " + evil));
        assertFalse(json(this.texts.of(entry(true, evil, null, null))).contains("click_event"));
        assertEquals("cred line", in("\u00A7cred\n line"));
    }
    // endregion

    // region Lines
    @Test
    void aButtonIsShortAndTheRestInTheDetails() {
        HistoryEntry entry = entry(false, "space shop", null, null);
        Component row = view(false).shortRow(entry, NOW);
        assertEquals("\u22121,5k Einkauf im Shop \u00B7 danach 12,3k \u00B7 vor 3 Stunden", plain(row));
        assertTrue(json(row).contains("red"));
        assertEquals(
                "28.12.2026, 18:05 auf Space\nBetrag: 1,5k Space Coins\nDanach: 12,3k Space Coins (12.345)",
                plain(view(false).details(entry)));
    }

    @Test
    void theConsoleReadsEverythingInTheLine() {
        List<Component> lines = lines(1, 2, entry(true, "daily", null, null));
        assertEquals(
                "+1,5k T\u00E4gliche Belohnung \u00B7 danach 12.345 \u00B7 28.12.2026, 18:05", plain(lines.get(1)));
        assertTrue(plain(lines.getLast()).contains("Seite 1/2 /coins history 2"), plain(lines.getLast()));
        assertFalse(json(lines.getLast()).contains("click"));
        assertTrue(json(lines.get(1)).contains("green"));
    }

    @Test
    void onePageNeedsNoArrows() {
        assertEquals(2, lines(1, 1, entry(true, "daily", null, null)).size());
    }

    @Test
    void withABankTheServerIsNamed() {
        HistoryEntry daily = entry(true, "daily", null, null);
        assertTrue(plain(view(true).shortRow(daily, NOW)).contains("danach 12,3k auf Space"));
        HistoryEntry move =
                new HistoryEntry(false, 1_500, 12_345L, 2_000L, "bank deposit", "space", null, CREATED, null, null);
        String line = plain(view(true).shortRow(move, NOW));
        assertTrue(line.startsWith("\u22121,5k Auf die Bank gebracht \u00B7 danach 12,3k auf Space, Bank 2k"), line);
        assertTrue(plain(view(true).details(move)).contains("Auf der Bank: 2k"));
    }

    @Test
    void anotherModeIsNamed() {
        HistoryEntry daily = new HistoryEntry(
                true, 1_500, 12_345L, null, "daily", "space", new PlayMode("lucky_block"), CREATED, null, null);
        assertTrue(plain(view(false).shortRow(daily, NOW)).contains("danach 12,3k auf Space (lucky_block)"));
        assertTrue(plain(view(false).details(daily)).startsWith("28.12.2026, 18:05 auf Space (lucky_block)"));
    }
    // endregion

    // region Helpers
    private HistoryView view(boolean bank) {
        MoneySettings settings = new MoneySettings("Space Coins", 100, 10, 5, 30, bank, 10);
        return new HistoryView(
                settings,
                this.texts,
                new PlayModes(Logger.getLogger(HistoryViewTest.class.getName()), this.messages),
                this.messages);
    }

    private List<Component> lines(int page, int pages, HistoryEntry entry) {
        return view(false)
                .lines(
                        Component.text("Verlauf"),
                        new HistoryPage(List.of(entry), page, pages),
                        number -> "/coins history " + number);
    }

    private static HistoryEntry entry(boolean incoming, String reason, @Nullable UUID other, @Nullable String name) {
        return new HistoryEntry(incoming, 1_500, 12_345L, null, reason, "space", null, CREATED, other, name);
    }

    private String in(String reason) {
        return reason(entry(true, reason, null, null));
    }

    private String out(String reason) {
        return reason(entry(false, reason, null, null));
    }

    private String reason(HistoryEntry entry) {
        return plain(this.texts.of(entry));
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    private static String json(Component text) {
        return GsonComponentSerializer.gson().serialize(text);
    }
    // endregion
}
