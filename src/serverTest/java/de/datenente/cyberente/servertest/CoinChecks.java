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
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.money.CoinItems;
import de.datenente.cyberente.money.CoinItems.Outcome;
import de.datenente.cyberente.money.MoneyModule;
import de.datenente.cyberente.money.MoneyService;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Money as an item with a real database, and players without a client who hold it. */
final class CoinChecks {

    private static final NamespacedKey NUMBER = new NamespacedKey("cyberente", "space_coin");
    private static final int COINS = 20;
    private static final int CLICKS = 10;

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final MoneyChecks database;
    private final MoneyService money;
    private final CoinItems coins;
    private final Command command;

    CoinChecks(CoreServerTest test, CyberEnteCore core, MoneyChecks database) {
        this.test = test;
        this.core = core;
        this.database = database;
        this.money = core.getMoney().orElseThrow();
        this.coins = core.getCoins().orElseThrow();
        this.command = core.getCyberEnteCommands().stream()
                .filter(command -> command.getName().equals("coins"))
                .findFirst()
                .orElseThrow();
    }

    void run() {
        this.test.check("money becomes an item and money again", this::withdrawsAndPaysIn);
        this.test.check("/coins pay gives money to another player", this::paysAPlayer);
        this.test.check("everybody sees the richest, but no other balance", this::showsTheRichest);
        this.test.check("only money that is there becomes an item", this::keepsTheLimits);
        this.test.check("without room the money stays", this::needsRoom);
        this.test.check("a copy of an item is worth nothing", this::paysTheFirstCopyOnly);
        this.test.check("items clicked on two servers at once pay once", this::paysOnceOnTwoServers);
        this.test.check("a made-up item is worth nothing", this::knowsItsNumbers);
        this.test.check("an item brings money to another server with a bank", this::crossesServers);
        this.test.check("the server gives an item for a key once", this::givesOnce);
        this.test.check("lost items come back as money once", this::returnsWhatGotLost);
        this.test.check("/give makes items with a number each", this::handsOut);
    }

    static void failsWithoutDatabase(CoreServerTest test, CyberEnteCore core) throws Exception {
        CoinItems coins = core.getCoins().orElseThrow();
        try {
            await(coins.issue(5, "test"));
            throw new AssertionError("made an item without a database");
        } catch (ExecutionException expected) {
            // Nothing was booked
        }
        ItemHolder anna = new ItemHolder(test);
        anna.items.setItem(0, withNumber(ItemStack.of(Material.GOLD_NUGGET), UUID.randomUUID()));
        click(test, anna);
        eventually(() -> anna.fake.lastMessage().contains("Datenbank"), "no hint");
        anna.first();
    }

    // region Checks
    private void paysAPlayer() throws Exception {
        ItemHolder anna = rich(2_500);
        UUID ben = UUID.randomUUID();
        String name = "Ben" + ben.toString().substring(0, 8);
        await(this.core.getDatabases().getPlayerDatabase().createOrUpdate(ben, name));
        this.test.onServer(() -> this.command.execute(anna.player(), "coins", new String[] {"pay", name, "1000"}));
        eventually(() -> anna.fake.lastMessage().contains("1k Space Coins gegeben"), "not told what was paid");
        isTrue(anna.fake.lastMessage().contains("1,5k Space Coins"), anna.fake.lastMessage());
        is(1_500, balance(anna));
        is(1_000, await(this.money.balance(ben)));
    }

    private void showsTheRichest() throws Exception {
        ItemHolder anna = rich(0);
        UUID ben = UUID.randomUUID();
        String name = "Top" + ben.toString().substring(0, 8);
        await(this.money.open(ben, name));
        await(this.money.set(ben, 900_000_000, "test"));
        anna.fake.answer("hasPermission", args -> !"cyberente.money.others".equals(args[0]));
        this.test.onServer(() -> this.command.execute(anna.player(), "coins", new String[] {"see", name}));
        isTrue(anna.fake.lastMessage().contains("nur dein eigenes"), anna.fake.lastMessage());
        this.test.onServer(() -> this.command.execute(anna.player(), "coins", new String[] {"top"}));
        eventually(() -> anna.fake.heard("900M"), "not in the list");
        await(this.money.set(ben, 0, "test"));
    }

    private void withdrawsAndPaysIn() throws Exception {
        ItemHolder anna = rich(100);
        withdraw(anna, "40");
        ItemStack item = anna.first();
        same("40 Space Coins", FakePlayer.plain(item.effectiveName()));
        is(1, item.getMaxStackSize());
        is(1, anna.saved);
        is(60, balance(anna));
        is(1, rows("owner = '" + anna.id() + "' AND amount = 40 AND redeemed IS NULL"));
        eventually(() -> rows("owner = '" + anna.id() + "' AND delivered IS NOT NULL") == 1, "not delivered");
        is(1, log("payer = '" + anna.id() + "' AND reason = 'coin withdraw' AND amount = 40 AND payerBalance = 60"));

        // The second click comes while the first one is being booked
        this.test.onServer(() -> {
            interact(anna);
            interact(anna);
            return true;
        });
        eventually(() -> anna.items.isEmpty(), "still there");
        is(100, balance(anna));
        is(1, log("receiver = '" + anna.id() + "' AND reason = 'coin redeem' AND receiverBalance = 100"));
        is(1, rows("owner = '" + anna.id() + "' AND redeemedBy = '" + anna.id() + "' AND redeemedOn = 'test'"));
    }

    private void keepsTheLimits() throws Exception {
        ItemHolder anna = rich(100);
        for (String amount : List.of("101", "0", "-5", "1.5", "viel", "1000001")) {
            int before = anna.fake.messages();
            execute(anna, amount);
            eventually(() -> anna.fake.messages() > before, "no answer to " + amount);
            isTrue(anna.items.isEmpty(), "an item for " + amount);
        }
        is(100, balance(anna));
        is(0, rows("owner = '" + anna.id() + "'"));
        is(1, log("payer = '" + anna.id() + "' OR receiver = '" + anna.id() + "'"));
        execute(anna);
        eventually(() -> anna.fake.dialogs() == 1, "no menu");
    }

    private void needsRoom() throws Exception {
        ItemHolder anna = rich(100);
        for (int slot = 0; slot < ItemHolder.SLOTS; slot++) anna.items.setItem(slot, ItemStack.of(Material.DIRT));
        execute(anna, "10");
        isTrue(anna.fake.lastMessage().contains("voll"), anna.fake.lastMessage());
        is(0, rows("owner = '" + anna.id() + "'"));

        // Gone, or full since the check
        anna.online = false;
        same(Outcome.ACCOUNT, await(this.coins.give(anna.player(), 10, "test")));
        anna.online = true;
        same(Outcome.ACCOUNT, await(this.coins.give(anna.player(), 10, "test")));
        is(120, balance(anna));
        is(2, log("receiver = '" + anna.id() + "' AND reason = 'coin return'"));
        is(0, rows("owner = '" + anna.id() + "' AND redeemed IS NULL"));
    }

    private void paysTheFirstCopyOnly() throws Exception {
        ItemHolder anna = rich(100);
        ItemHolder ben = rich(0);
        withdraw(anna, "70");
        ItemStack item = anna.first();
        ben.items.setItem(0, item.clone());
        anna.items.setItem(3, item.clone());
        click(this.test, ben);
        eventually(() -> ben.items.isEmpty(), "still there");
        is(70, balance(ben));
        click(this.test, anna);
        eventually(() -> anna.items.isEmpty(), "the copies are still there");
        eventually(() -> anna.fake.lastMessage().contains("Kopie"), "not told that it is a copy");
        is(30, balance(anna));
        ben.items.setItem(0, item.clone());
        click(this.test, ben);
        eventually(() -> ben.items.isEmpty(), "still there");
        eventually(() -> ben.fake.lastMessage().contains("schon eingezahlt"), "not told that it is paid");
        is(70, balance(ben));
    }

    private void paysOnceOnTwoServers() throws Exception {
        List<MoneyModule> servers = this.database.modules().subList(0, 2);
        List<UUID> players = List.of(UUID.randomUUID(), UUID.randomUUID());
        List<CompletableFuture<Object>> clicks = new ArrayList<>();
        for (int coin = 0; coin < COINS; coin++) {
            UUID number = number(await(this.coins.issue(7, "test")));
            for (int i = 0; i < CLICKS; i++) {
                CoinItems server = servers.get(i % 2).getCoins().orElseThrow();
                clicks.add(call(server, "redeem", players.get(i / 2 % 2), number));
            }
        }
        int paid = 0;
        for (CompletableFuture<Object> click : clicks) {
            if (await(click).toString().contains("PAID")) paid++;
        }
        is(COINS, paid);
        is(7 * COINS, await(this.money.balance(players.getFirst())) + await(this.money.balance(players.getLast())));
    }

    private void knowsItsNumbers() throws Exception {
        ItemHolder anna = rich(0);
        ItemStack real = await(this.coins.issue(5, "test"));
        for (String number : List.of(UUID.randomUUID().toString(), "1", "' OR 1=1 --")) {
            ItemStack forged = real.clone();
            forged.editMeta(meta -> meta.getPersistentDataContainer().set(NUMBER, PersistentDataType.STRING, number));
            anna.items.setItem(0, forged);
            int before = anna.fake.messages();
            click(this.test, anna);
            eventually(() -> anna.fake.messages() > before, "no answer");
            isTrue(anna.fake.lastMessage().contains("nichts wert"), anna.fake.lastMessage());
            anna.first();
        }
        is(0, balance(anna));
        // Only the number counts, not what the item says
        ItemStack boasting = await(this.coins.issue(900, "test"));
        anna.items.setItem(0, withNumber(boasting, number(real)));
        click(this.test, anna);
        eventually(() -> anna.items.isEmpty(), "still there");
        is(5, balance(anna));
    }

    private void crossesServers() throws Exception {
        MoneyModule one = this.database.modules().get(2);
        MoneyModule two = this.database.modules().get(3);
        ItemHolder anna = new ItemHolder(this.test);
        await(one.getService().deposit(anna.id(), 50, "test"));
        await(call(one.getCoins().orElseThrow(), "withdraw", anna.player(), 30L));
        await(call(two.getCoins().orElseThrow(), "redeem", anna.id(), number(anna.first())));
        is(20, await(one.getService().balance(anna.id())));
        is(30, await(two.getService().balance(anna.id())));
        is(0, await(one.getService().onBank(anna.id())));
        is(1, rows("owner = '" + anna.id() + "' AND server = 'one' AND redeemedOn = 'two'"));
    }

    private void givesOnce() throws Exception {
        ItemHolder anna = rich(0);
        String key = "test:mission:" + anna.id();
        same(Outcome.ITEM, await(this.coins.give(anna.player(), 25, "mission test", key)));
        same(Outcome.ALREADY_GIVEN, await(this.coins.give(anna.player(), 25, "mission test", key)));
        isTrue(await(this.coins.issue(25, "loot test", key)).isEmpty(), "made twice");
        is(1, rows("owner = '" + anna.id() + "'"));
        is(1, log("bookingKey = '" + key + "' AND payer IS NULL AND receiver IS NULL AND reason = 'mission test'"));
        click(this.test, anna);
        eventually(() -> anna.items.isEmpty(), "still there");
        is(25, balance(anna));
        for (long amount : new long[] {0, -1, CoinItems.MAX_AMOUNT + 1L}) {
            try {
                this.coins.issue(amount, "test");
            } catch (IllegalArgumentException expected) {
                continue;
            }
            throw new AssertionError("made an item of " + amount);
        }
    }

    /** As if the server had stopped between the booking and the handing out. */
    private void returnsWhatGotLost() throws Exception {
        ItemHolder anna = rich(100);
        withdraw(anna, "40");
        withdraw(anna, "30");
        ItemStack lost = anna.first();
        eventually(() -> rows("owner = '" + anna.id() + "' AND delivered IS NOT NULL") == 2, "not delivered");
        UUID number = number(lost);
        await(this.core
                .getDatabases()
                .getPlayerDatabase()
                .supplyAsync(
                        "lose an item",
                        session -> session.createNativeMutationQuery(
                                        "UPDATE money_coins SET delivered = NULL WHERE coinNumber = '" + number + "'")
                                .executeUpdate()));
        same(0L, await(call(this.coins, "returnLost", anna.id(), Instant.EPOCH)));
        same(40L, await(call(this.coins, "returnLost", anna.id(), Instant.now())));
        same(0L, await(call(this.coins, "returnLost", anna.id(), Instant.now())));
        is(70, balance(anna));
        // Should the item have arrived after all, it is worth nothing
        click(this.test, anna);
        eventually(() -> anna.items.getItem(0) == null, "still there");
        is(70, balance(anna));
    }

    private void handsOut() throws Exception {
        ExtraItems items = this.core.getExtraItems();
        isTrue(items.ids().contains("space_coin"), "unknown");
        isTrue(items.create("space_coin", Map.of("wert", "5")).isEmpty(), "can be copied");
        ItemHolder anna = rich(0);
        FakePlayer admin = new FakePlayer(this.test);
        ExtraItems.HandOut handOut = items.handOut("space_coin").orElseThrow();
        handOut.give(admin.player(), anna.player(), Map.of("wert", "25"), 3);
        eventually(() -> admin.lastMessage().contains("25 Space Coins"), "no answer");
        isTrue(!number(anna.first()).equals(number(anna.items.getItem(1))), "the same number twice");
        is(3, rows("owner = '" + anna.id() + "' AND amount = 25 AND reason = 'coin give by Fake'"));
        handOut.give(admin.player(), anna.player(), Map.of(), 1);
        isTrue(admin.lastMessage().contains("wert"), admin.lastMessage());
    }
    // endregion

    // region Helpers
    private ItemHolder rich(long amount) throws Exception {
        ItemHolder holder = new ItemHolder(this.test);
        if (amount > 0) await(this.money.deposit(holder.id(), amount, "test"));
        return holder;
    }

    private void execute(ItemHolder holder, String... amount) throws Exception {
        List<String> args = new ArrayList<>(List.of("withdraw"));
        args.addAll(List.of(amount));
        this.test.onServer(() -> this.command.execute(holder.player(), "coins", args.toArray(String[]::new)));
    }

    private void withdraw(ItemHolder holder, String amount) throws Exception {
        int before = holder.fake.messages();
        execute(holder, amount);
        eventually(() -> holder.fake.messages() > before, "no answer");
        isTrue(holder.fake.lastMessage().contains("abgehoben"), holder.fake.lastMessage());
    }

    private static void click(CoreServerTest test, ItemHolder holder) throws Exception {
        test.onServer(() -> interact(holder));
    }

    private static boolean interact(ItemHolder holder) {
        return new PlayerInteractEvent(
                        holder.player(),
                        Action.RIGHT_CLICK_AIR,
                        holder.items.getItem(0),
                        null,
                        BlockFace.SELF,
                        EquipmentSlot.HAND)
                .callEvent();
    }

    private static ItemStack withNumber(ItemStack item, UUID number) {
        item.editMeta(
                meta -> meta.getPersistentDataContainer().set(NUMBER, PersistentDataType.STRING, number.toString()));
        return item;
    }

    private static UUID number(ItemStack item) {
        return UUID.fromString(item.getPersistentDataContainer().get(NUMBER, PersistentDataType.STRING));
    }

    /** What only the core itself may do, on the second server of the test. */
    @SuppressWarnings("unchecked")
    private static CompletableFuture<Object> call(CoinItems coins, String name, Object... args) throws Exception {
        for (Method method : CoinItems.class.getDeclaredMethods()) {
            if (!method.getName().equals(name) || method.getParameterCount() != args.length) continue;
            method.setAccessible(true);
            return (CompletableFuture<Object>) method.invoke(coins, args);
        }
        throw new AssertionError("no " + name);
    }

    private long balance(ItemHolder holder) throws Exception {
        return await(this.money.balance(holder.id()));
    }

    private long rows(String where) throws Exception {
        return this.database.number("SELECT COUNT(*) FROM money_coins WHERE " + where);
    }

    private long log(String where) throws Exception {
        return this.database.number("SELECT COUNT(*) FROM money_log WHERE " + where);
    }
    // endregion
}
