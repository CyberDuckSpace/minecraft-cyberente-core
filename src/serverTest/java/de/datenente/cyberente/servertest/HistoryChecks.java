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
package de.datenente.cyberente.servertest;

import static de.datenente.cyberente.servertest.MoneyChecks.is;
import static de.datenente.cyberente.servertest.MoneyChecks.same;
import static de.datenente.cyberente.servertest.ServerTestPlugin.await;
import static de.datenente.cyberente.servertest.ServerTestPlugin.eventually;
import static de.datenente.cyberente.servertest.ServerTestPlugin.isTrue;

import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.money.MoneyService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

/** {@code /coins history} with real bookings. */
final class HistoryChecks {

    /** In the console. */
    private static final int PAGE = 8;

    /** In the chat of a player. */
    private static final int MENU_PAGE = 14;

    private static final String OTHERS = "cyberente.money.others";

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final MoneyChecks database;
    private final MoneyService money;
    private final Command command;

    HistoryChecks(CoreServerTest test, CyberEnteCore core, MoneyChecks database) {
        this.test = test;
        this.core = core;
        this.database = database;
        this.money = core.getMoney().orElseThrow();
        this.command = command(core);
    }

    private static Command command(CyberEnteCore core) {
        return core.getCyberEnteCommands().stream()
                .filter(command -> command.getName().equals("coins"))
                .findFirst()
                .orElseThrow();
    }

    void run() {
        this.test.check("the history shows what came and went, newest first", this::showsOwnBookings);
        this.test.check("the history names both sides of a payment", this::namesTheOther);
        this.test.check("the history reads moves to and from the bank", this::showsBankMoves);
        this.test.check("the history has pages", this::turnsPages);
        this.test.check("the history is a form on Bedrock", this::worksOnBedrock);
        this.test.check("only admins see the history of others", this::guardsOthers);
        this.test.check("the history works as a typed command", this::isTyped);
        this.test.check("/coins leads to the history", this::isLinked);
    }

    static void failsWithoutDatabase(CoreServerTest test, CyberEnteCore core) throws Exception {
        Reader anna = new Reader(test);
        test.onServer(() -> command(core).execute(anna.fake.player(), "coins", new String[] {"history"}));
        eventually(() -> anna.text().contains("Datenbank"), "no hint");
    }

    // region Checks
    private void showsOwnBookings() throws Exception {
        Reader anna = new Reader(this.test);
        this.read(anna);
        isTrue(anna.text().contains("Noch gibt es keine Buchungen"), anna.text());
        await(this.money.deposit(anna.id(), 2_000, "start"));
        await(this.money.withdraw(anna.id(), 500, "space shop"));
        await(this.money.set(anna.id(), 1_234, "set by CONSOLE"));
        await(this.money.deposit(anna.id(), 1, "<red>quest</red>"));
        this.read(anna);
        isTrue(anna.text().contains("Space Coins: dein Verlauf"), anna.text());
        same(
                List.of(
                        "+1 <red>quest</red> \u00B7 danach 1,2k \u00B7 gerade eben",
                        "\u2212266 Von der Konsole neu festgelegt \u00B7 danach 1,2k \u00B7 gerade eben",
                        "\u2212500 Einkauf im Shop \u00B7 danach 1,5k \u00B7 gerade eben",
                        "+2k Startgeld \u00B7 danach 2k \u00B7 gerade eben"),
                anna.bookings());
        anna.fake.click(anna.fake.line("Von der Konsole"));
        eventually(() -> anna.text().contains("1,2k Space Coins (1.234)"), "no details");
        anna.fake.click(anna.fake.line("Zurück"));
        eventually(() -> anna.bookings().size() == 4, "no way back");
    }

    private void namesTheOther() throws Exception {
        Reader anna = new Reader(this.test);
        Reader ben = new Reader(this.test);
        await(this.money.open(anna.id(), "PayAnna"));
        await(this.money.open(ben.id(), "PayBen"));
        await(this.money.deposit(anna.id(), 50, "daily"));
        await(this.money.transfer(anna.id(), ben.id(), 20, "pay"));
        this.read(anna);
        same("\u221220 An PayBen gegeben \u00B7 danach 30 \u00B7 gerade eben", anna.booking(0));
        this.read(ben);
        same(List.of("+20 Von PayAnna bekommen \u00B7 danach 20 \u00B7 gerade eben"), ben.bookings());
    }

    private void showsBankMoves() throws Exception {
        Reader anna = new Reader(this.test);
        MoneyService wallet = this.database.modules().get(2).getService();
        await(this.money.deposit(anna.id(), 100, "test"));
        await(wallet.fromBank(anna.id(), 70));
        await(wallet.toBank(anna.id(), 30));
        this.read(anna);
        is(3, anna.bookings().size());
        same("\u221230 Auf die Bank gebracht \u00B7 danach 40 auf One, Bank 60 \u00B7 gerade eben", anna.booking(0));
        same("+70 Von der Bank geholt \u00B7 danach 70 auf One, Bank 30 \u00B7 gerade eben", anna.booking(1));
    }

    private void turnsPages() throws Exception {
        Reader anna = this.withBookings(MENU_PAGE + 3);
        this.read(anna);
        is(MENU_PAGE, anna.bookings().size());
        isTrue(anna.booking(0).startsWith("+17 "), anna.text());
        anna.fake.click(anna.fake.line("Seite 2 von 2"));
        eventually(() -> anna.bookings().size() == 3, "not turned");
        isTrue(anna.booking(0).startsWith("+3 "), anna.text());
        for (String last : List.of("2", "4", "99999999999999999999")) {
            this.read(anna, last);
            isTrue(anna.booking(0).startsWith("+3 "), last + ": " + anna.text());
        }
        for (String first : List.of("0", "-7")) {
            this.read(anna, first);
            isTrue(anna.booking(0).startsWith("+17 "), first + ": " + anna.text());
        }
        this.read(anna, "Fake", "viel");
        same("viel ist keine Seite, nimm eine ganze Zahl.", anna.text());
        this.read(anna, "Fake", "1", "2");
        isTrue(anna.text().contains("/coins history [spieler] [seite]"), anna.text());
    }

    private void worksOnBedrock() throws Exception {
        Reader anna = this.withBookings(1);
        anna.fake.joinWith("Geyser");
        this.execute(anna, "history");
        eventually(() -> anna.fake.dialogs() == 1, "no form");
    }

    private void guardsOthers() throws Exception {
        Reader ben = this.withBookings(1);
        String name = "His" + ben.id().toString().substring(0, 8);
        await(this.money.open(ben.id(), name));
        Reader anna = new Reader(this.test);
        anna.fake.answer("hasPermission", args -> !OTHERS.equals(args[0]));
        for (String[] words : List.of(new String[] {name}, new String[] {name, "2"})) {
            this.read(anna, words);
            same("Du kannst nur dein eigenes Geld sehen.", anna.text());
        }
        this.read(anna, "fake");
        isTrue(anna.text().contains("Noch gibt es keine Buchungen"), "own name: " + anna.text());

        Reader admin = new Reader(this.test);
        this.read(admin, name.toLowerCase());
        isTrue(admin.text().contains("Verlauf von " + name), admin.text());
        admin.fake.answer("hasPermission", args -> !OTHERS.equals(args[0]));
        admin.fake.click(admin.fake.line("Spielzeit"));
        eventually(() -> admin.text().contains("nur dein eigenes Geld"), "an old menu still works");
        admin.fake.answer("hasPermission", args -> true);
        this.read(admin, "nobody-knows");
        isTrue(admin.text().contains("war noch nie auf dem Server"), admin.text());
    }

    private void isTyped() throws Exception {
        Reader ben = this.withBookings(PAGE + 1);
        String name = "Typ" + ben.id().toString().substring(0, 8);
        await(this.money.open(ben.id(), name));
        List<Component> answers = new CopyOnWriteArrayList<>();
        CommandSender admin = this.test.getServer().createCommandSender(answers::add);
        for (String page : List.of("", " 0", " 2", " 77")) {
            answers.clear();
            this.test.onServer(() -> this.test.getServer().dispatchCommand(admin, "coins history " + name + page));
            String expected = page.isEmpty() || page.equals(" 0") ? "Seite 1/2" : "Seite 2/2";
            eventually(
                    () -> !answers.isEmpty()
                            && FakePlayer.plain(answers.getLast()).contains(expected),
                    "'" + page + "': " + answers);
        }
    }

    private void isLinked() throws Exception {
        Reader anna = new Reader(this.test);
        this.execute(anna);
        eventually(() -> anna.text().contains("[Verlauf]"), "no link");
        same("/coins history", runs(anna, "[Verlauf]"));
        same("/coins withdraw", runs(anna, "[Als Item abheben]"));
    }
    // endregion

    // region Helpers
    /** Somebody who got 1, then 2, then 3 ... */
    private Reader withBookings(int count) throws Exception {
        Reader reader = new Reader(this.test);
        for (int amount : IntStream.rangeClosed(1, count).toArray()) {
            await(this.money.deposit(reader.id(), amount, "playtime"));
        }
        return reader;
    }

    private void read(Reader reader, String... words) throws Exception {
        String[] args = new String[words.length + 1];
        args[0] = "history";
        System.arraycopy(words, 0, args, 1, words.length);
        int before = reader.fake.messages();
        this.execute(reader, args);
        eventually(() -> reader.fake.messages() > before, "no answer to " + String.join(" ", args));
    }

    /** The command behind a link. */
    private static String runs(Reader reader, String link) {
        ClickEvent<?> click = reader.fake.line(link);
        return ((ClickEvent.Payload.Text) click.payload()).value();
    }

    private void execute(Reader reader, String... args) throws Exception {
        this.test.onServer(() -> this.command.execute(reader.fake.player(), "coins", args));
    }

    /** A player with menus in the chat. */
    private static final class Reader {

        private final FakePlayer fake;

        Reader(CoreServerTest test) {
            this.fake = new FakePlayer(test);
            MenuStyle.CHAT.save(this.fake.player());
        }

        UUID id() {
            return this.fake.player().getUniqueId();
        }

        String text() {
            return this.fake.lastMessage();
        }

        /** The lines with money, without the mark and the picture in front of them. */
        List<String> bookings() {
            return this.text()
                    .lines()
                    .filter(line -> line.contains("danach"))
                    .map(line -> line.replaceFirst("^[^+\\u2212]*", ""))
                    .toList();
        }

        String booking(int index) {
            return this.bookings().get(index);
        }
    }
    // endregion
}
