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
import static de.datenente.cyberente.servertest.ServerTestPlugin.await;
import static de.datenente.cyberente.servertest.ServerTestPlugin.eventually;
import static de.datenente.cyberente.servertest.ServerTestPlugin.isTrue;

import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.money.Amounts;
import de.datenente.cyberente.money.Booking;
import de.datenente.cyberente.money.MoneyModule;
import de.datenente.cyberente.money.MoneyService;
import de.datenente.cyberente.money.MoneySettings;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import org.bukkit.event.player.PlayerJoinEvent;

/** What the modes had of their own goes into the one purse: once per player, whoever starts when and whatever breaks. */
final class PocketChecks {

    private static final String LUCKY = "/lucky_block";
    private static final String RECIPES = "/random_recipes";

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final MoneyChecks database;

    PocketChecks(CoreServerTest test, CyberEnteCore core, MoneyChecks database) {
        this.test = test;
        this.core = core;
        this.database = database;
    }

    void run() {
        this.test.check("pocket: money of all modes is added, also for who never comes back", this::addsAll);
        this.test.check("pocket: a second start adds nothing", this::addsOnce);
        this.test.check("pocket: servers that start at once add it once, with bookings in between", this::atOnce);
        this.test.check("pocket: a crash in between takes everything back", this::survivesACrash);
        this.test.check("pocket: what has no room stays and comes later", this::waitsForRoom);
        this.test.check("pocket: who joins has his money before the others", this::addsOnJoin);
        this.test.check("pocket: without a bank it goes to the money of all servers", this::worksWithoutABank);
    }

    // region Checks

    private void addsAll() throws Exception {
        String wallet = newWallet();
        UUID anna = UUID.randomUUID();
        UUID ben = UUID.randomUUID();
        put(anna, wallet, 10);
        put(anna, wallet + LUCKY, 30);
        put(anna, wallet + RECIPES, 12);
        put(ben, wallet + LUCKY, 5);
        put(ben, wallet + RECIPES, 0);
        // Of another server, whose name begins the same
        put(ben, wallet + "2" + LUCKY, 99);
        MoneyService money = started(wallet).getService();
        is(52, await(money.balance(anna)));
        is(5, await(money.balance(ben)));
        is(
                30,
                number("SELECT balance FROM money_wallets WHERE playerUuid = '" + anna + "' AND scope = '" + wallet
                        + LUCKY + "' AND counted IS NOT NULL"));
        is(
                1,
                number("SELECT COUNT(*) FROM money_wallets WHERE playerUuid = '" + ben
                        + "' AND balance = 99 AND counted IS NULL"));
        is(1, log(anna, "amount = 30 AND playMode = 'lucky_block' AND server = 'pocket'"));
        is(1, log(anna, "amount = 12 AND playMode = 'random_recipes'"));
        is(1, log(ben, "amount = 5"));
    }

    private void addsOnce() throws Exception {
        String wallet = newWallet();
        UUID anna = UUID.randomUUID();
        put(anna, wallet + LUCKY, 40);
        MoneyService money = started(wallet).getService();
        is(40, await(money.balance(anna)));
        await(money.withdraw(anna, 25, "test"));
        is(15, await(started(wallet).getService().balance(anna)));
        // Somebody cleared the marks: the log still knows it
        execute("UPDATE money_wallets SET counted = NULL WHERE playerUuid = '" + anna + "'");
        is(15, await(started(wallet).getService().balance(anna)));
        is(1, log(anna, "amount = 40"));
    }

    private void atOnce() throws Exception {
        String wallet = newWallet();
        List<UUID> players = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            UUID player = UUID.randomUUID();
            players.add(player);
            if (i % 2 == 0) put(player, wallet, 100);
            put(player, wallet + LUCKY, 7);
            put(player, wallet + RECIPES, 20);
        }
        MoneyService running =
                MoneyChecks.module(this.core, "pocket", wallet, true).getService();
        CountDownLatch go = new CountDownLatch(1);
        List<CompletableFuture<MoneyModule>> servers = new ArrayList<>();
        List<CompletableFuture<Booking>> bookings = new ArrayList<>();
        try (ExecutorService threads = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                servers.add(CompletableFuture.supplyAsync(
                        () -> {
                            try {
                                go.await();
                            } catch (InterruptedException ex) {
                                throw new IllegalStateException(ex);
                            }
                            return MoneyChecks.module(this.core, "pocket", wallet, true);
                        },
                        threads));
            }
            go.countDown();
            for (UUID player : players) bookings.add(running.deposit(player, 3, "test"));
            for (CompletableFuture<MoneyModule> server : servers) await(server);
        }
        for (CompletableFuture<Booking> booking : bookings)
            isTrue(await(booking).isDone(), "not booked");
        allCounted(wallet);
        for (int i = 0; i < players.size(); i++) is(i % 2 == 0 ? 130 : 30, await(running.balance(players.get(i))));
        is(
                80,
                number("SELECT COUNT(*) FROM money_log WHERE reason = 'pocket merge' AND receiver IN ('"
                        + String.join(
                                "','", players.stream().map(UUID::toString).toList()) + "')"));
    }

    /** The connection dies after the mark and the log, right before the money: nothing of it may stay. */
    private void survivesACrash() throws Exception {
        String wallet = newWallet();
        UUID anna = UUID.randomUUID();
        // Before the lock: a start changes the tables, which waits for it
        MoneyModule module = started(wallet);
        put(anna, wallet, 10);
        put(anna, wallet + LUCKY, 30);
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<Object> lock = this.core
                .getDatabases()
                .getPlayerDatabase()
                .supplyAsync("lock a purse", session -> {
                    session.createNativeQuery(
                                    "SELECT balance FROM money_wallets WHERE playerUuid = '" + anna + "' AND scope = '"
                                            + wallet + "' FOR UPDATE",
                                    Long.class)
                            .getResultList();
                    locked.countDown();
                    try {
                        return release.await(30, TimeUnit.SECONDS);
                    } catch (InterruptedException ex) {
                        throw new IllegalStateException(ex);
                    }
                });
        try {
            isTrue(locked.await(10, TimeUnit.SECONDS), "no lock");
            join(module, anna);
            killWaiting();
            is(0, log(anna, "TRUE"));
            is(
                    0,
                    number("SELECT COUNT(*) FROM money_wallets WHERE playerUuid = '" + anna
                            + "' AND counted IS NOT NULL"));
        } finally {
            release.countDown();
            await(lock);
        }
        MoneyService next = started(wallet).getService();
        eventually(() -> await(next.balance(anna)) == 40 + once(module), "not added after the crash");
        is(1, log(anna, "TRUE"));
    }

    /** Until it gives up: after the first lost connection it may try once more. */
    private void killWaiting() throws Exception {
        String waiting = " FROM information_schema.processlist WHERE id <> CONNECTION_ID() AND info LIKE"
                + " '%UPDATE money_wallets SET balance%'";
        eventually(() -> number("SELECT COUNT(*)" + waiting) == 1, "nobody waits for the purse");
        int quiet = 0;
        for (int i = 0; i < 100 && quiet < 10; i++) {
            long connection = number("SELECT COALESCE(MAX(id), 0)" + waiting);
            quiet = connection == 0 ? quiet + 1 : 0;
            if (connection != 0) execute("KILL CONNECTION " + connection);
            TimeUnit.MILLISECONDS.sleep(200);
        }
        isTrue(quiet == 10, "still waiting");
    }

    private void waitsForRoom() throws Exception {
        String wallet = newWallet();
        UUID anna = UUID.randomUUID();
        put(anna, wallet, Amounts.MAX);
        put(anna, wallet + LUCKY, 30);
        put(anna, wallet + RECIPES, 0);
        MoneyModule full = MoneyChecks.module(this.core, "pocket", wallet, true);
        // The second one is counted, so the first one was tried
        eventually(() -> open(wallet) == 1, "not tried");
        is(Amounts.MAX, await(full.getService().balance(anna)));
        is(0, log(anna, "TRUE"));
        await(full.getService().set(anna, 1, "test"));
        is(31, await(started(wallet).getService().balance(anna)));
    }

    private void addsOnJoin() throws Exception {
        String wallet = newWallet();
        UUID anna = UUID.randomUUID();
        MoneyModule module = started(wallet);
        // Left by another server with an old version, after this one looked for all
        put(anna, wallet + LUCKY, 30);
        join(module, anna);
        eventually(() -> await(module.getService().balance(anna)) == 30 + once(module), "not added");
        is(1, log(anna, "amount = 30"));
    }

    private void worksWithoutABank() throws Exception {
        String wallet = newWallet();
        UUID anna = UUID.randomUUID();
        put(anna, wallet + LUCKY, 30);
        MoneyModule module = MoneyChecks.module(this.core, "pocket", wallet, false);
        allCounted(wallet);
        await(module.getService().deposit(anna, 4, "test"));
        is(
                34,
                number("SELECT balance FROM money_accounts WHERE playerUuid = '" + anna + "' AND scope = '"
                        + MoneyChecks.BANK_SCOPE + "'"));
    }

    // endregion

    // region Helpers

    private static String newWallet() {
        return "server:" + UUID.randomUUID();
    }

    private static void join(MoneyModule module, UUID player) {
        module.onJoin(new PlayerJoinEvent(MoneyChecks.player(player, "Pocket"), Component.empty()));
    }

    /** What a new player gets. */
    private static long once(MoneyModule module) {
        MoneySettings settings = module.getService().getSettings();
        return settings.startingBalance() + settings.dailyReward();
    }

    private MoneyModule started(String wallet) throws Exception {
        MoneyModule module = MoneyChecks.module(this.core, "pocket", wallet, true);
        allCounted(wallet);
        return module;
    }

    private void allCounted(String wallet) throws Exception {
        eventually(() -> open(wallet) == 0, "not all purses are counted");
    }

    private long open(String wallet) throws Exception {
        return number("SELECT COUNT(*) FROM money_wallets WHERE counted IS NULL AND scope LIKE '" + wallet + "/%'");
    }

    private void put(UUID player, String scope, long balance) throws Exception {
        execute("INSERT INTO money_wallets (scope, playerUuid, balance, revision) VALUES ('" + scope + "', '" + player
                + "', " + balance + ", 1)");
    }

    private long log(UUID player, String where) throws Exception {
        return number("SELECT COUNT(*) FROM money_log WHERE reason = 'pocket merge' AND receiver = '" + player
                + "' AND " + where);
    }

    private long number(String sql) throws Exception {
        return this.database.number(sql);
    }

    private void execute(String sql) throws Exception {
        await(this.core
                .getDatabases()
                .getPlayerDatabase()
                .supplyAsync(
                        "prepare",
                        session -> session.createNativeMutationQuery(sql).executeUpdate()));
    }

    // endregion
}
