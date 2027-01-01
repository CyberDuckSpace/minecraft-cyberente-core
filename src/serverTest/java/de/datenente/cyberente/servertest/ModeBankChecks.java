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
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.money.Account;
import de.datenente.cyberente.money.Booking;
import de.datenente.cyberente.money.MoneyModule;
import de.datenente.cyberente.money.MoneyService;
import de.datenente.cyberente.money.MoneySettings;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerJoinEvent;

/** One bank for two modes on two servers, and money that comes by itself only once for all modes of a server. */
final class ModeBankChecks {

    private static final int BOOKINGS = 600;

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final MoneyChecks database;
    private final PlayMode mode;
    private final World home;
    private final World away;
    private final MoneyModule one;
    private final MoneyModule two;
    private final MoneyService main;
    private final MoneyService there;

    /** @param mode of {@code away} */
    ModeBankChecks(
            CoreServerTest test, CyberEnteCore core, MoneyChecks database, PlayMode mode, World home, World away) {
        this.test = test;
        this.core = core;
        this.database = database;
        this.mode = mode;
        this.home = home;
        this.away = away;
        this.one = database.modules().get(2);
        this.two = database.modules().get(3);
        this.main = this.one.getService();
        this.there = this.main.in(mode);
    }

    void run() {
        this.test.check("modes: the bank is the same in all, also on another server", this::shareTheBank);
        this.test.check("modes: the top list has each purse and the bank once", this::countsNobodyTwice);
        this.test.check("modes: parallel moves of two modes on two servers keep the sum", this::keepTheSum);
        // As if it were the server the players are on
        Bukkit.getPluginManager().registerEvents(this.one, this.test);
        try {
            this.test.check("modes: who changes the mode while he pays in has lost nothing", this::leavesWhilePayingIn);
            this.test.check(
                    "modes: who changes the mode while he withdraws has it there", this::leavesWhileWithdrawing);
            this.test.check("modes: who leaves the server during a move has lost nothing", this::quitsMeanwhile);
            this.test.check("modes: start money and daily reward come once for all", this::rewardsOnce);
            this.test.check("modes: start money from before the modes counts", this::knowsOldRewards);
            this.test.check("modes: playtime of all modes counts together", this::countsPlaytimeTogether);
        } finally {
            HandlerList.unregisterAll(this.one);
        }
    }

    // region Bank
    private void shareTheBank() throws Exception {
        MoneyService thereOnTwo = this.two.getService().in(this.mode);
        UUID anna = UUID.randomUUID();
        // Money on the bank from before there were modes
        execute("INSERT INTO money_accounts (scope, playerUuid, name, balance, revision, playMinutes)"
                + " VALUES ('group:bank', '" + anna + "', 'ModeOld', 500, 3, 0)");
        is(500, await(this.there.onBank(anna)));
        await(this.main.deposit(anna, 100, "test"));
        await(this.main.toBank(anna, 60));
        is(560, await(this.there.onBank(anna)));
        Booking got = await(this.there.fromBank(anna, 200));
        is(360, got.payer().amount());
        is(200, got.receiver().amount());
        await(thereOnTwo.fromBank(anna, 360));
        isTrue(!await(this.main.fromBank(anna, 1)).isDone(), "more than there was");
        is(40, await(this.main.balance(anna)));
        is(200, await(this.there.balance(anna)));
        is(360, await(thereOnTwo.balance(anna)));
        is(0, await(this.two.getService().balance(anna)));
        is(1, log("payer = '" + anna + "' AND reason = 'bank deposit' AND playMode IS NULL"));
        is(2, log("payer = '" + anna + "' AND reason = 'bank withdraw' AND playMode = '" + this.mode.id() + "'"));
        is(1, number("SELECT COUNT(*) FROM money_accounts WHERE playerUuid = '" + anna + "'"));
        is(0, number("SELECT COUNT(*) FROM money_accounts WHERE scope LIKE '%/%'"));
        is(
                1,
                number("SELECT COUNT(*) FROM money_wallets WHERE playerUuid = '" + anna + "' AND scope = 'server:one/"
                        + this.mode.id() + "' AND balance = 200"));
    }

    private void countsNobodyTwice() throws Exception {
        UUID anna = UUID.randomUUID();
        await(this.main.open(anna, "ModeRich"));
        await(this.there.open(anna, "ModeRich"));
        await(this.main.deposit(anna, 1_000, "test"));
        await(this.main.toBank(anna, 700));
        await(this.there.deposit(anna, 20, "test"));
        await(this.two.getService().in(this.mode).deposit(anna, 5, "test"));
        is(1_000, onceInTheTop(this.main, anna));
        is(720, onceInTheTop(this.there, anna));
        is(700, onceInTheTop(this.two.getService(), anna));
        is(705, onceInTheTop(this.two.getService().in(this.mode), anna));
        // Only on the bank and never in this mode
        UUID ben = UUID.randomUUID();
        await(this.main.open(ben, "ModeSaver"));
        await(this.main.deposit(ben, 30, "test"));
        await(this.main.toBank(ben, 30));
        is(30, onceInTheTop(this.there, ben));
    }

    private static long onceInTheTop(MoneyService money, UUID player) throws Exception {
        List<Account> found = await(money.top(10_000)).stream()
                .filter(account -> account.player().equals(player))
                .toList();
        is(1, found.size());
        return found.getFirst().balance();
    }

    private void keepTheSum() throws Exception {
        UUID anna = UUID.randomUUID();
        MoneyService otherServer = this.two.getService();
        List<MoneyService> purses = List.of(this.main, this.there, otherServer, otherServer.in(this.mode));
        for (MoneyService purse : purses) await(purse.deposit(anna, 200, "test"));
        List<CompletableFuture<Booking>> bookings = new ArrayList<>();
        for (int i = 0; i < BOOKINGS; i++) {
            MoneyService purse = purses.get(i % purses.size());
            long amount = ThreadLocalRandom.current().nextLong(1, 200);
            boolean toBank = ThreadLocalRandom.current().nextBoolean();
            bookings.add(toBank ? purse.toBank(anna, amount) : purse.fromBank(anna, amount));
        }
        int booked = 0;
        for (CompletableFuture<Booking> booking : bookings) {
            if (await(booking).isDone()) booked++;
        }
        isTrue(booked > 0, "nothing was moved");
        long sum = await(this.main.onBank(anna));
        isTrue(sum >= 0, "bank " + sum);
        for (MoneyService purse : purses) {
            long balance = await(purse.balance(anna));
            isTrue(balance >= 0, "balance " + balance);
            sum += balance;
        }
        is(4 * 200, sum);
        is(booked, log("payer = '" + anna + "' AND receiver = '" + anna + "'"));
    }
    // endregion

    // region Changes during a move
    private void leavesWhilePayingIn() throws Exception {
        try (TestPlayer player = joined("ModeLeavesIn")) {
            long before = balance(this.main, player);
            CompletableFuture<Booking> move;
            try (AccountLock lock = new AccountLock(this.core, player.id())) {
                move = this.main.of(player.id()).toBank(player.id(), 30);
                go(player, this.away);
                isTrue(!move.isDone(), "did not wait");
            }
            isTrue(await(move).status() == Booking.Status.BOOKED, "not booked");
            is(before - 30, balance(this.main, player));
            is(0, balance(this.there, player));
            is(30, await(this.there.onBank(player.id())));
            // What he wanted: the same money in the other mode
            await(this.main.of(player.id()).fromBank(player.id(), 30));
            is(30, balance(this.there, player));
            is(0, await(this.main.onBank(player.id())));
        }
    }

    private void leavesWhileWithdrawing() throws Exception {
        try (TestPlayer player = joined("ModeLeavesOut")) {
            long before = balance(this.main, player);
            await(this.main.toBank(player.id(), 50));
            List<CompletableFuture<Booking>> moves = new ArrayList<>();
            try (AccountLock lock = new AccountLock(this.core, player.id())) {
                moves.add(this.main.of(player.id()).fromBank(player.id(), 30));
                go(player, this.away);
                // The bank has enough for one of them only
                MoneyService now = this.main.of(player.id());
                isTrue(now.mode().equals(this.mode), "still in " + now.mode());
                moves.add(now.fromBank(player.id(), 30));
                moves.add(now.fromBank(player.id(), 30));
                for (CompletableFuture<Booking> move : moves) isTrue(!move.isDone(), "did not wait");
            }
            int booked = 0;
            for (CompletableFuture<Booking> move : moves) {
                if (await(move).status() == Booking.Status.BOOKED) booked++;
            }
            is(1, booked);
            is(20, await(this.main.onBank(player.id())));
            long inMain = balance(this.main, player);
            long inMode = balance(this.there, player);
            is(before - 20, inMain + inMode);
            boolean wasFirst = await(moves.getFirst()).isDone();
            is(wasFirst ? 0 : 30, inMode);
        }
    }

    private void quitsMeanwhile() throws Exception {
        try (TestPlayer player = joined("ModeQuits")) {
            go(player, this.away);
            await(this.there.deposit(player.id(), 40, "test"));
            CompletableFuture<Booking> move;
            try (AccountLock lock = new AccountLock(this.core, player.id())) {
                move = this.main.of(player.id()).toBank(player.id(), 40);
                player.quit();
            }
            isTrue(await(move).status() == Booking.Status.BOOKED, "not booked");
            is(0, balance(this.there, player));
            is(40, await(this.two.getService().onBank(player.id())));
            is(
                    1,
                    log("payer = '" + player.id() + "' AND reason = 'bank deposit' AND playMode = '" + this.mode.id()
                            + "'"));
        }
    }
    // endregion

    // region Rewards
    private long once() {
        MoneySettings settings = this.main.getSettings();
        return settings.startingBalance() + settings.dailyReward();
    }

    private void rewardsOnce() throws Exception {
        try (TestPlayer player = joined("ModeRewards")) {
            go(player, this.away);
            go(player, this.home);
            is(once(), balance(this.main, player));
            is(0, balance(this.there, player));

            // He comes to the other server in the mode, and changes it while that one greets him
            go(player, this.away);
            MoneyService other = this.two.getService();
            Bukkit.getPluginManager().registerEvents(this.two, this.test);
            try {
                PlayerJoinEvent join = new PlayerJoinEvent(player.player(), Component.empty());
                for (int i = 0; i < 5; i++) this.two.onJoin(join);
                go(player, this.home);
                go(player, this.away);
            } finally {
                HandlerList.unregisterAll(this.two);
            }
            String rewards = "receiver = '" + player.id() + "' AND reason IN ('start', 'daily') AND server = 'two'";
            eventually(() -> log(rewards) == 2, "no start money on the other server");
            flush(player.id());
            is(2, log(rewards));
            is(once(), balance(other, player) + balance(other.in(this.mode), player));
            is(once(), balance(this.main, player) + balance(this.there, player));
        }
    }

    /** The first greeting of a player who is in the mode goes there; who had it from an older version gets nothing. */
    private void knowsOldRewards() throws Exception {
        MoneyService other = this.two.getService();
        try (TestPlayer fresh = joined("ModeFresh");
                TestPlayer old = joined("ModeVeteran")) {
            go(fresh, this.away);
            go(old, this.away);
            execute("INSERT INTO money_log (bookingKey, receiver, amount, reason, server, created) VALUES ('start:two:"
                    + old.id() + "', '" + old.id() + "', 100, 'start', 'two', NOW())");
            this.two.onJoin(new PlayerJoinEvent(fresh.player(), Component.empty()));
            this.two.onJoin(new PlayerJoinEvent(old.player(), Component.empty()));
            eventually(() -> balance(other.in(this.mode), fresh) == once(), "nothing in the mode he is in");
            int daily = other.getSettings().dailyReward();
            eventually(() -> balance(other.in(this.mode), old) == daily, "no daily reward");
            flush(old.id());
            is(daily, balance(other.in(this.mode), old));
            is(0, balance(other, fresh));
            is(0, balance(other, old));
        }
    }

    private void countsPlaytimeTogether() throws Exception {
        try (TestPlayer player = joined("ModePlaytime")) {
            int due = this.main.getSettings().playtimeMinutes();
            go(player, this.away);
            // All but one minute in the main mode, the last one here. Not before he is here: the timer of the server
            // counts, too
            execute("UPDATE money_accounts SET playMinutes = " + (due - 1) + " WHERE scope = 'group:bank'"
                    + " AND playerUuid = '" + player.id() + "'");
            String paid = "receiver = '" + player.id() + "' AND reason = 'playtime'";
            countMinute();
            eventually(() -> log(paid) == 1, "not paid");
            countMinute();
            flush(player.id());
            is(1, log(paid + " AND playMode = '" + this.mode.id() + "'"));
            is(1, log(paid));
        }
    }

    /** What the timer does once a minute. */
    private void countMinute() throws Exception {
        Method minute = MoneyModule.class.getDeclaredMethod("minute");
        minute.setAccessible(true);
        this.test.onServer(() -> minute.invoke(this.one));
    }
    // endregion

    // region Helpers
    /** With the start money of the first server, and nothing on the bank. */
    private TestPlayer joined(String name) throws Exception {
        TestPlayer player = TestPlayer.joined(this.test, name);
        eventually(
                () -> log("receiver = '" + player.id() + "' AND reason IN ('start', 'daily')") == 4, "no start money");
        // The server itself has no bank: its start money is where the others have theirs
        await(this.core.getMoney().orElseThrow().set(player.id(), 0, "test"));
        return player;
    }

    private void go(TestPlayer player, World world) throws Exception {
        player.teleport(world);
        PlayMode wanted = this.core.getPlayModes().of(world);
        eventually(() -> this.core.getPlayModes().of(player.id()).equals(wanted), "not in the mode " + wanted);
    }

    /** Waits for what both servers have in their queues. */
    private void flush(UUID player) throws Exception {
        List<CompletableFuture<Long>> last = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            last.add((i % 2 == 0 ? this.main : this.two.getService()).balance(player));
        }
        for (CompletableFuture<Long> balance : last) await(balance);
    }

    private static long balance(MoneyService money, TestPlayer player) throws Exception {
        return await(money.balance(player.id()));
    }

    private long log(String where) throws Exception {
        return number("SELECT COUNT(*) FROM money_log WHERE " + where);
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
