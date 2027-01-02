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

import static de.datenente.cyberente.servertest.ServerTestPlugin.await;
import static de.datenente.cyberente.servertest.ServerTestPlugin.eventually;
import static de.datenente.cyberente.servertest.ServerTestPlugin.isTrue;

import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.money.Account;
import de.datenente.cyberente.money.Amounts;
import de.datenente.cyberente.money.Booking;
import de.datenente.cyberente.money.Booking.Status;
import de.datenente.cyberente.money.MoneyModule;
import de.datenente.cyberente.money.MoneyScopes;
import de.datenente.cyberente.money.MoneyService;
import de.datenente.cyberente.money.MoneySettings;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;

/** Money with a real database. Two modules with their own connections stand for two servers. */
final class MoneyChecks {

    private static final int BOOKINGS = 300;
    private static final int ACCOUNTS = 5;
    private static final long START = 200;

    private final CyberEnteCore core;
    private final MoneyModule firstServer;
    private final MoneyModule secondServer;
    private final MoneyService one;
    private final MoneyService two;
    private final MoneyModule firstWithBank;
    private final MoneyModule secondWithBank;
    private final MoneyService walletOne;
    private final MoneyService walletTwo;

    /** A console command. */
    @FunctionalInterface
    interface Console {
        void run(String line) throws Exception;
    }

    MoneyChecks(CyberEnteCore core) {
        this.core = core;
        this.firstServer = module(core, "one", false);
        this.secondServer = module(core, "two", false);
        this.one = this.firstServer.getService();
        this.two = this.secondServer.getService();
        this.firstWithBank = module(core, "one", true);
        this.secondWithBank = module(core, "two", true);
        this.walletOne = this.firstWithBank.getService();
        this.walletTwo = this.secondWithBank.getService();
    }

    /** Without a bank, then with one; two servers each. */
    List<MoneyModule> modules() {
        return List.of(this.firstServer, this.secondServer, this.firstWithBank, this.secondWithBank);
    }

    /** All servers of the check share one bank, as with the standard {@code sync}. */
    static final String BANK_SCOPE = "group:bank";

    private static MoneyModule module(CyberEnteCore core, String server, boolean bank) {
        return module(core, server, "server:" + server, bank);
    }

    /** @param wallet key of its purses */
    static MoneyModule module(CyberEnteCore core, String server, String wallet, boolean bank) {
        MoneySettings settings = core.getCoreConfig().getMoneySettings();
        return new MoneyModule(
                core,
                core.getDatabases(),
                core.getCoreConfig().getSharedDatabase(),
                server,
                new MoneyScopes(wallet, BANK_SCOPE),
                new MoneySettings(
                        settings.currency(),
                        settings.startingBalance(),
                        settings.dailyReward(),
                        settings.playtimeReward(),
                        settings.playtimeMinutes(),
                        bank,
                        settings.topLimit()),
                true,
                core.getTaskScheduler(),
                core.getMessages(),
                core.getMenus(),
                core.getAfkState(),
                core.getPlayerNames(),
                core.getPlayModes());
    }

    static void failsWithoutDatabase(CyberEnteCore core) throws Exception {
        MoneyService money = core.getMoney().orElseThrow();
        isTrue(!money.isAvailable(), "database is there");
        try {
            await(money.deposit(UUID.randomUUID(), 5, "test"));
        } catch (ExecutionException expected) {
            return;
        }
        throw new AssertionError("booked without a database");
    }

    void books() throws Exception {
        UUID anna = UUID.randomUUID();
        UUID ben = UUID.randomUUID();
        is(0, await(this.one.balance(anna)));
        is(50, await(this.one.deposit(anna, 50, "test")).balance());
        is(20, await(this.two.withdraw(anna, 30, "test")).balance());
        Booking paid = await(this.one.transfer(anna, ben, 15, "test"));
        same(Status.BOOKED, paid.status());
        is(5, paid.balance());
        is(5, await(this.two.balance(anna)));
        is(15, await(this.two.balance(ben)));
        is(3, count("payer = '" + anna + "' OR receiver = '" + anna + "'"));
        is(
                1,
                count("payer = '" + anna + "' AND receiver = '" + ben
                        + "' AND amount = 15 AND payerBalance = 5 AND receiverBalance = 15 AND server = 'one'"));
    }

    void keepsTheLimits() throws Exception {
        UUID anna = UUID.randomUUID();
        UUID rich = UUID.randomUUID();
        Booking refused = await(this.one.withdraw(anna, 1, "test"));
        same(Status.NOT_ENOUGH, refused.status());
        await(this.one.deposit(anna, 10, "test"));
        await(this.one.deposit(rich, Amounts.MAX, "test"));
        same(
                Status.NOT_ENOUGH,
                await(this.one.transfer(anna, UUID.randomUUID(), 11, "test")).status());
        same(
                Status.ACCOUNT_FULL,
                await(this.one.transfer(anna, rich, 10, "test")).status());
        same(
                Status.ACCOUNT_FULL,
                await(this.one.deposit(rich, Amounts.MAX, "test")).status());
        is(10, await(this.one.balance(anna)));
        is(Amounts.MAX, await(this.one.balance(rich)));
        is(1, count("payer = '" + anna + "' OR receiver = '" + anna + "'"));
        await(this.one.set(rich, 0, "test"));
    }

    void booksAKeyOnce() throws Exception {
        UUID anna = UUID.randomUUID();
        String key = "test:" + anna;
        same(Status.BOOKED, await(this.one.deposit(anna, 7, "test", key)).status());
        Booking again = await(this.two.deposit(anna, 7, "test", key));
        same(Status.ALREADY_BOOKED, again.status());
        is(7, again.balance());
        // A refused booking does not use its key up
        String later = "later:" + anna;
        same(Status.NOT_ENOUGH, await(this.one.withdraw(anna, 8, "test", later)).status());
        await(this.one.deposit(anna, 1, "test"));
        same(Status.BOOKED, await(this.one.withdraw(anna, 8, "test", later)).status());
        same(
                Status.ALREADY_BOOKED,
                await(this.one.withdraw(anna, 8, "test", later)).status());
        is(0, await(this.one.balance(anna)));
    }

    void booksAKeyOnceOnTwoServers() throws Exception {
        UUID anna = UUID.randomUUID();
        List<CompletableFuture<Booking>> bookings = new ArrayList<>();
        for (int i = 0; i < BOOKINGS; i++) {
            String key = "race:" + i / 6 + ":" + anna;
            bookings.add((i % 2 == 0 ? this.one : this.two).deposit(anna, 1, "test", key));
        }
        is(BOOKINGS / 6, statuses(bookings, Status.BOOKED));
        is(BOOKINGS / 6, await(this.one.balance(anna)));
    }

    void keepsTheSum() throws Exception {
        List<UUID> players = new ArrayList<>();
        for (int i = 0; i < ACCOUNTS; i++) {
            players.add(UUID.randomUUID());
            await(this.one.deposit(players.get(i), START, "test"));
        }
        List<CompletableFuture<Booking>> bookings = new ArrayList<>();
        for (int i = 0; i < 2 * BOOKINGS; i++) {
            int from = ThreadLocalRandom.current().nextInt(ACCOUNTS);
            int to = (from + 1 + ThreadLocalRandom.current().nextInt(ACCOUNTS - 1)) % ACCOUNTS;
            long amount = ThreadLocalRandom.current().nextLong(1, START);
            bookings.add(
                    (i % 2 == 0 ? this.one : this.two).transfer(players.get(from), players.get(to), amount, "test"));
        }
        int booked = statuses(bookings, Status.BOOKED);
        isTrue(booked > 0, "no transfer went through");
        long sum = 0;
        long logged = 0;
        for (UUID player : players) {
            long balance = await(this.two.balance(player));
            isTrue(balance >= 0, "balance " + balance);
            sum += balance;
            long in = number("SELECT COALESCE(SUM(amount), 0) FROM money_log WHERE receiver = '" + player + "'");
            long out = number("SELECT COALESCE(SUM(amount), 0) FROM money_log WHERE payer = '" + player + "'");
            is(balance, in - out);
            logged += number("SELECT COUNT(*) FROM money_log WHERE payer = '" + player + "'");
        }
        is(ACCOUNTS * START, sum);
        is(booked, logged);
    }

    void withdrawsOnlyWhatIsThere() throws Exception {
        UUID anna = UUID.randomUUID();
        await(this.one.deposit(anna, 100, "test"));
        List<CompletableFuture<Booking>> bookings = new ArrayList<>();
        for (int i = 0; i < BOOKINGS; i++) {
            bookings.add((i % 2 == 0 ? this.one : this.two).withdraw(anna, 3, "test"));
        }
        is(33, statuses(bookings, Status.BOOKED));
        is(1, await(this.one.balance(anna)));
    }

    void greetsOnce() throws Exception {
        UUID anna = UUID.randomUUID();
        MoneySettings settings = this.one.getSettings();
        long once = settings.startingBalance() + settings.dailyReward();
        PlayerJoinEvent join = new PlayerJoinEvent(player(anna, "Greeted"), Component.empty());
        for (int i = 0; i < 10; i++) {
            this.firstServer.onJoin(join);
            this.secondServer.onJoin(join);
        }
        eventually(() -> await(this.one.balance(anna)) >= once, "no money");
        // Behind the joins in the queues of both servers
        List<CompletableFuture<Long>> last = new ArrayList<>();
        for (int i = 0; i < BOOKINGS; i++) last.add((i % 2 == 0 ? this.one : this.two).balance(anna));
        for (CompletableFuture<Long> balance : last) await(balance);
        is(once, await(this.one.balance(anna)));
        is(1, count("receiver = '" + anna + "' AND reason = 'start'"));
        is(1, count("receiver = '" + anna + "' AND reason = 'daily'"));
    }

    void findsAndSets() throws Exception {
        UUID anna = UUID.randomUUID();
        await(this.one.open(anna, "TopAnna"));
        is(500_000, await(this.one.set(anna, 500_000, "test")).balance());
        Account found = await(this.two.find("topanna")).orElseThrow();
        same(anna, found.player());
        same("TopAnna", await(this.two.top(1)).getFirst().name());
        is(0, await(this.two.set(anna, 0, "test")).balance());
        isTrue(await(this.one.find("nobody")).isEmpty(), "found nobody");
    }

    void runsCommands(Console console) throws Exception {
        UUID ben = UUID.randomUUID();
        String name = "Ben" + ben.toString().substring(0, 8);
        // Known from before there was money
        await(this.core.getDatabases().getPlayerDatabase().createOrUpdate(ben, name));
        console.run("coins admin add " + name + " 40");
        eventually(() -> await(this.one.balance(ben)) == 40, "add");
        console.run("money admin remove " + name + " 15");
        eventually(() -> await(this.one.balance(ben)) == 25, "remove");
        console.run("coins admin set " + name + " 3");
        eventually(() -> await(this.one.balance(ben)) == 3, "set");
        console.run("coins admin remove " + name + " 4");
        console.run("coins see " + name);
        console.run("coins top");
        is(1, count("receiver = '" + ben + "' AND amount = 40 AND reason = 'add by CONSOLE'"));
        is(3, await(this.one.balance(ben)));
    }

    // region Bank
    void theBankConnectsTheServers() throws Exception {
        UUID anna = UUID.randomUUID();
        // From the time before the bank
        await(this.one.deposit(anna, 500, "test"));
        is(500, await(this.walletOne.onBank(anna)));
        is(0, await(this.walletOne.balance(anna)));
        Booking got = await(this.walletOne.fromBank(anna, 200));
        same(Status.BOOKED, got.status());
        is(300, got.payer().amount());
        is(200, got.receiver().amount());
        is(0, await(this.walletTwo.balance(anna)));
        is(50, await(this.walletOne.toBank(anna, 150)).payer().amount());
        await(this.walletTwo.fromBank(anna, 450));
        is(50, await(this.walletOne.balance(anna)));
        is(450, await(this.walletTwo.balance(anna)));
        is(0, await(this.walletOne.onBank(anna)));
        is(2, count("payer = '" + anna + "' AND receiver = '" + anna + "' AND reason = 'bank withdraw'"));
        is(
                1,
                count("payer = '" + anna + "' AND reason = 'bank deposit' AND amount = 150 AND payerBalance = 50"
                        + " AND receiverBalance = 450 AND server = 'one'"));
    }

    void theBankKeepsTheLimits() throws Exception {
        UUID anna = UUID.randomUUID();
        await(this.walletOne.deposit(anna, 10, "test"));
        Booking refused = await(this.walletOne.toBank(anna, 11));
        same(Status.NOT_ENOUGH, refused.status());
        is(10, refused.balance());
        same(Status.NOT_ENOUGH, await(this.walletOne.fromBank(anna, 1)).status());
        same(Status.NOT_ENOUGH, await(this.walletTwo.withdraw(anna, 1, "test")).status());
        await(this.one.deposit(anna, Amounts.MAX, "test"));
        same(Status.ACCOUNT_FULL, await(this.walletOne.toBank(anna, 1)).status());
        same(
                Status.ACCOUNT_FULL,
                await(this.walletOne.fromBank(anna, Amounts.MAX)).status());
        is(10, await(this.walletOne.balance(anna)));
        is(Amounts.MAX, await(this.walletOne.onBank(anna)));
        await(this.one.set(anna, 0, "test"));
    }

    void theBankKeepsTheSum() throws Exception {
        UUID anna = UUID.randomUUID();
        await(this.walletOne.deposit(anna, START, "test"));
        await(this.walletTwo.deposit(anna, START, "test"));
        List<CompletableFuture<Booking>> bookings = new ArrayList<>();
        for (int i = 0; i < 2 * BOOKINGS; i++) {
            MoneyService server = i % 2 == 0 ? this.walletOne : this.walletTwo;
            long amount = ThreadLocalRandom.current().nextLong(1, START);
            boolean toBank = ThreadLocalRandom.current().nextBoolean();
            bookings.add(toBank ? server.toBank(anna, amount) : server.fromBank(anna, amount));
        }
        int booked = statuses(bookings, Status.BOOKED);
        isTrue(booked > 0, "nothing was moved");
        long one = await(this.walletOne.balance(anna));
        long two = await(this.walletTwo.balance(anna));
        long bank = await(this.walletOne.onBank(anna));
        isTrue(one >= 0 && two >= 0 && bank >= 0, one + ", " + two + ", " + bank);
        is(2 * START, one + two + bank);
        is(booked, count("payer = '" + anna + "' AND receiver = '" + anna + "'"));
    }

    void everyServerPaysWithABank() throws Exception {
        UUID anna = UUID.randomUUID();
        MoneySettings settings = this.walletOne.getSettings();
        long once = settings.startingBalance() + settings.dailyReward();
        PlayerJoinEvent join = new PlayerJoinEvent(player(anna, "Saver"), Component.empty());
        for (int i = 0; i < 5; i++) {
            this.firstWithBank.onJoin(join);
            this.secondWithBank.onJoin(join);
        }
        eventually(() -> await(this.walletOne.balance(anna)) >= once, "no money on the first server");
        eventually(() -> await(this.walletTwo.balance(anna)) >= once, "no money on the second server");
        is(2, count("receiver = '" + anna + "' AND reason = 'start'"));
        is(2, count("receiver = '" + anna + "' AND reason = 'daily'"));
        is(once, await(this.walletOne.find("saver")).orElseThrow().balance());
        await(this.walletOne.deposit(anna, 600_000, "test"));
        await(this.walletOne.toBank(anna, 600_000));
        Account richest = await(this.walletTwo.top(1)).getFirst();
        same(anna, richest.player());
        // Its own money and the bank, not what she has on the first server
        is(once + 600_000, richest.balance());
        await(this.walletOne.deposit(anna, 50, "test"));
        is(once + 600_050, await(this.walletOne.top(1)).getFirst().balance());
        is(once + 600_000, await(this.walletTwo.top(1)).getFirst().balance());
        await(this.one.set(anna, 0, "test"));
    }
    // endregion

    /** On the main thread, where most plugins call Vault. */
    @SuppressWarnings("deprecation")
    static void booksThroughVault(CyberEnteCore core) {
        Economy vault = Bukkit.getServicesManager().load(Economy.class);
        isTrue(vault != null, "no economy");
        same("CyberEnte", vault.getName());
        isTrue(vault.isEnabled(), "off");
        OfflinePlayer anna = Bukkit.getOfflinePlayer(UUID.randomUUID());
        isTrue(!vault.hasAccount(anna), "has an account");
        isTrue(vault.depositPlayer(anna, 20).transactionSuccess(), "deposit");
        isTrue(vault.hasAccount(anna), "has no account");
        same(20.0, vault.getBalance(anna));
        isTrue(vault.has(anna, 20) && !vault.has(anna, 21), "has");
        same(5.0, vault.withdrawPlayer(anna, "world", 15).balance);
        isTrue(!vault.withdrawPlayer(anna, 6).transactionSuccess(), "took too much");
        isTrue(!vault.withdrawPlayer(anna, 1.5).transactionSuccess(), "took half a coin");
        isTrue(!vault.withdrawPlayer(anna, -1).transactionSuccess(), "took a negative amount");
        isTrue(!vault.depositPlayer("nobody-knows", 5).transactionSuccess(), "paid nobody");
        same(5.0, vault.getBalance(anna));
        same("1.234 Space Coins", vault.format(1234));
    }

    // region Helpers
    static Player player(UUID id, String name) {
        return (Player) Proxy.newProxyInstance(
                MoneyChecks.class.getClassLoader(),
                new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> name;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static int statuses(List<CompletableFuture<Booking>> bookings, Status wanted) throws Exception {
        int count = 0;
        for (CompletableFuture<Booking> booking : bookings) {
            if (await(booking).status() == wanted) count++;
        }
        return count;
    }

    private long count(String where) throws Exception {
        return number("SELECT COUNT(*) FROM money_log WHERE " + where);
    }

    long number(String sql) throws Exception {
        return await(this.core
                .getDatabases()
                .getPlayerDatabase()
                .supplyAsync(
                        "check",
                        session -> session.createNativeQuery(sql, Long.class).getSingleResult()));
    }

    static void is(long expected, long actual) {
        isTrue(expected == actual, "expected " + expected + " but was " + actual);
    }

    static void same(Object expected, Object actual) {
        isTrue(expected.equals(actual), "expected " + expected + " but was " + actual);
    }
    // endregion
}
