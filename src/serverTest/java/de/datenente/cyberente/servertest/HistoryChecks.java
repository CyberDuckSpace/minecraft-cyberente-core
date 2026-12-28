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
import de.datenente.cyberente.money.MoneyService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

/** {@code /coins history} with real bookings. */
final class HistoryChecks {

    private static final int PAGE = 8;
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
        return core.getCommands().stream()
                .filter(command -> command.getName().equals("coins"))
                .findFirst()
                .orElseThrow();
    }

    void run() {
        this.test.check("the history shows what came and went, newest first", this::showsOwnBookings);
        this.test.check("the history names both sides of a payment", this::namesTheOther);
        this.test.check("the history reads moves to and from the bank", this::showsBankMoves);
        this.test.check("the history has pages", this::turnsPages);
        this.test.check("the history has commands to type on Bedrock", this::worksOnBedrock);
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
        isTrue(anna.line(0).contains("Noch gibt es keine Buchungen"), anna.text());

        await(this.money.deposit(anna.id(), 2_000, "start"));
        await(this.money.withdraw(anna.id(), 500, "space shop"));
        await(this.money.set(anna.id(), 1_234, "set by CONSOLE"));
        await(this.money.deposit(anna.id(), 1, "<red>quest</red>"));
        this.read(anna);
        is(5, anna.lines.size());
        isTrue(anna.line(0).contains("Space Coins: dein Verlauf"), anna.text());
        same("+1 <red>quest</red> \u00B7 danach 1,2k \u00B7 gerade eben", anna.line(1));
        same("\u2212266 Von der Konsole neu festgelegt \u00B7 danach 1,2k \u00B7 gerade eben", anna.line(2));
        same("\u2212500 Einkauf im Shop \u00B7 danach 1,5k \u00B7 gerade eben", anna.line(3));
        same("+2k Startgeld \u00B7 danach 2k \u00B7 gerade eben", anna.line(4));
        String hover = GsonComponentSerializer.gson().serialize(anna.lines.get(2));
        isTrue(hover.contains("1,2k Space Coins (1.234)"), hover);
    }

    private void namesTheOther() throws Exception {
        Reader anna = new Reader(this.test);
        Reader ben = new Reader(this.test);
        await(this.money.open(anna.id(), "PayAnna"));
        await(this.money.open(ben.id(), "PayBen"));
        await(this.money.deposit(anna.id(), 50, "daily"));
        await(this.money.transfer(anna.id(), ben.id(), 20, "pay"));
        this.read(anna);
        same("\u221220 An PayBen gegeben \u00B7 danach 30 \u00B7 gerade eben", anna.line(1));
        this.read(ben);
        is(2, ben.lines.size());
        same("+20 Von PayAnna bekommen \u00B7 danach 20 \u00B7 gerade eben", ben.line(1));
    }

    private void showsBankMoves() throws Exception {
        Reader anna = new Reader(this.test);
        MoneyService wallet = this.database.modules().get(2).getService();
        await(this.money.deposit(anna.id(), 100, "test"));
        await(wallet.fromBank(anna.id(), 70));
        await(wallet.toBank(anna.id(), 30));
        this.read(anna);
        is(4, anna.lines.size());
        same("\u221230 Auf die Bank gebracht \u00B7 danach 40 auf One, Bank 60 \u00B7 gerade eben", anna.line(1));
        same("+70 Von der Bank geholt \u00B7 danach 70 auf One, Bank 30 \u00B7 gerade eben", anna.line(2));
    }

    private void turnsPages() throws Exception {
        Reader anna = this.withBookings(2 * PAGE + 3);
        this.read(anna);
        is(PAGE + 2, anna.lines.size());
        isTrue(anna.line(1).startsWith("+19 "), anna.text());
        isTrue(anna.line(PAGE + 1).contains("Seite 1/3"), anna.text());
        same(List.of("/coins history 2"), anna.commands());
        this.read(anna, "2");
        isTrue(anna.line(1).startsWith("+11 ") && anna.line(PAGE).startsWith("+4 "), anna.text());
        same(List.of("/coins history 1", "/coins history 3"), anna.commands());
        this.read(anna, "3");
        is(5, anna.lines.size());
        isTrue(anna.line(3).startsWith("+1 "), anna.text());

        for (String first : List.of("0", "-7")) {
            this.read(anna, first);
            isTrue(anna.text().contains("Seite 1/3"), first + ": " + anna.text());
        }
        for (String last : List.of("4", "99999999999999999999")) {
            this.read(anna, last);
            isTrue(anna.text().contains("Seite 3/3"), last + ": " + anna.text());
        }
        this.read(anna, "Fake", "viel");
        same("viel ist keine Seite, nimm eine ganze Zahl.", anna.text());
        this.read(anna, "Fake", "1", "2");
        isTrue(anna.text().contains("/coins history [spieler] [seite]"), anna.text());
    }

    private void worksOnBedrock() throws Exception {
        Reader anna = this.withBookings(PAGE + 1);
        anna.fake.joinWith("Geyser");
        this.read(anna);
        isTrue(anna.text().contains("Seite 1/2 /coins history 2"), anna.text());
        is(0, anna.commands().size());
        isTrue(!anna.text().contains("gerade eben"), "the time is only in the hover");
    }

    private void guardsOthers() throws Exception {
        Reader ben = this.withBookings(PAGE + 1);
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
        this.read(admin, name);
        isTrue(admin.line(0).contains("Verlauf von " + name), admin.text());
        same(List.of("/coins history " + name + " 2"), admin.commands());
        this.read(admin, name.toLowerCase(), "2");
        isTrue(admin.line(1).startsWith("+1 "), admin.text());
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
        isTrue(anna.commands().contains("/coins history"), "not clickable");
        isTrue(anna.commands().contains("/coins withdraw"), "the other link is gone");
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
        this.execute(reader, args);
    }

    /** Waits for the answer; its lines come together from the thread of the database. */
    private void execute(Reader reader, String... args) throws Exception {
        reader.lines.clear();
        this.test.onServer(() -> this.command.execute(reader.fake.player(), "coins", args));
        eventually(() -> !reader.lines.isEmpty(), "no answer to " + String.join(" ", args));
        // One more trip through the queue of the database: then all lines are there
        await(this.money.balance(reader.id()));
    }

    /** A player who keeps every line. */
    private static final class Reader {

        private final FakePlayer fake;
        private final List<Component> lines = new CopyOnWriteArrayList<>();

        Reader(CoreServerTest test) {
            this.fake = new FakePlayer(test);
            this.fake.answer("sendMessage", args -> {
                this.lines.add((Component) args[0]);
                return null;
            });
        }

        UUID id() {
            return this.fake.player().getUniqueId();
        }

        String line(int index) {
            return FakePlayer.plain(this.lines.get(index));
        }

        String text() {
            return String.join("\n", this.lines.stream().map(FakePlayer::plain).toList());
        }

        /** What clicks in the last line run. */
        List<String> commands() {
            List<String> commands = new CopyOnWriteArrayList<>();
            collect(this.lines.getLast(), commands);
            return commands;
        }

        private static void collect(Component text, List<String> commands) {
            ClickEvent<?> click = text.clickEvent();
            if (click != null && click.payload() instanceof ClickEvent.Payload.Text run) commands.add(run.value());
            text.children().forEach(child -> collect(child, commands));
        }
    }
    // endregion
}
