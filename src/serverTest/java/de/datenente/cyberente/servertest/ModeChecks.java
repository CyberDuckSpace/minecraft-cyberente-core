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

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModeChangeEvent;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.money.Account;
import de.datenente.cyberente.money.CoinItems;
import de.datenente.cyberente.money.MoneyService;
import de.datenente.cyberente.serverdata.DataKind;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/** Two modes on one server: inventories, money and bank are apart, and what begins in one mode ends there. */
final class ModeChecks implements Listener {

    private static final String ID = "servertest_mode";
    private static final NamespacedKey COIN = new NamespacedKey("cyberente", "space_coin");

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final MoneyChecks database;
    private final PlayModes modes;
    /** As an old plugin has it, which knows nothing of modes. */
    private final MoneyService money;

    private final CoinItems coins;
    private final Command command;
    /** Whether a player had empty hands when the event came, by his id. */
    private final Map<UUID, Boolean> arrivedEmpty = new ConcurrentHashMap<>();

    private World home;
    private World away;
    private PlayMode mode;

    ModeChecks(CoreServerTest test, CyberEnteCore core, MoneyChecks database) {
        this.test = test;
        this.core = core;
        this.database = database;
        this.modes = core.getPlayModes();
        this.money = core.getMoney().orElseThrow();
        this.coins = core.getCoins().orElseThrow();
        this.command = core.getCyberEnteCommands().stream()
                .filter(command -> command.getName().equals("coins"))
                .findFirst()
                .orElseThrow();
    }

    void run() {
        this.home = Bukkit.getWorlds().get(0);
        this.away = Bukkit.getWorlds().get(1);
        this.test.check("modes: without one all worlds are as before", this::isAsBefore);
        WorldsConfig worlds = this.core.getWorldsConfig();
        this.test.getServer().getPluginManager().registerEvents(this, this.test);
        try {
            this.test.check("modes: a plugin adds one", () -> {
                this.mode =
                        this.test.onServer(() -> this.modes.register(ID, "Testmodus", List.of(this.away.getName())));
                isTrue(this.modes.of(this.away).equals(this.mode), "the world is not in it");
                isTrue(this.modes.of(this.home).isMain(), "the main world is in it");
            });
            if (this.mode == null) return;
            this.test.check("modes: inventory, money and start money are apart", this::keepsApart);
            this.test.check("modes: each has its own bank", this::hasItsOwnBank);
            this.test.check("modes: money and items from before are in the main mode", this::keepsWhatWasThere);
            this.test.check("modes: a payment ends in the mode it began in", this::paysWhereItBegan);
            this.test.check("modes: an item of a player who left the mode goes back to the account", this::takesItBack);
            this.test.check("modes: an item is only paid in its mode", this::paysItemsInTheirMode);
            this.test.check("modes: the top list and Vault count each for itself", this::countsForItself);
        } finally {
            HandlerList.unregisterAll((Listener) this);
            worlds.removeWorldGroup(ID);
            worlds.getModes().clear();
            worlds.save();
            this.modes.start(worlds);
        }
    }

    @EventHandler
    public void onChange(PlayModeChangeEvent event) {
        this.arrivedEmpty.put(
                event.getPlayer().getUniqueId(),
                event.getPlayer().getInventory().isEmpty());
    }

    // region Checks
    private void isAsBefore() throws Exception {
        isTrue(this.modes.all().equals(List.of(PlayMode.MAIN)), "modes: " + this.modes.all());
        try (TestPlayer player = TestPlayer.joined(this.test, "ModeNone")) {
            await(this.money.deposit(player.id(), 50, "test"));
            player.teleport(this.away);
            isTrue(this.money.of(player.id()) == this.money, "other money in another world");
            is(1, log("receiver = '" + player.id() + "' AND amount = 50 AND playMode IS NULL"));
            is(0, this.database.number("SELECT COUNT(*) FROM money_accounts WHERE scope LIKE '%/%'"));
        }
    }

    private void keepsApart() throws Exception {
        long start = this.money.getSettings().startingBalance()
                + this.money.getSettings().dailyReward();
        try (TestPlayer player = TestPlayer.joined(this.test, "ModeApart")) {
            eventually(() -> balance(this.money, player) == start, "no start money");
            await(this.money.deposit(player.id(), 500, "test"));
            give(player, ItemStack.of(Material.DIAMOND, 5));
            go(player, this.away);
            isTrue(Boolean.TRUE.equals(this.arrivedEmpty.get(player.id())), "the event came with the old items");
            isTrue(count(player, Material.DIAMOND) == 0, "took the items along");
            isTrue(!opensEnderChest(player), "the ender chest opens");
            MoneyService there = this.money.of(player.id());
            isTrue(there.mode().equals(this.mode), "money of " + there.mode());
            // The mode greets him itself
            eventually(() -> balance(there, player) == start, "start money there: " + balance(there, player));
            await(there.withdraw(player.id(), 30, "test"));
            give(player, ItemStack.of(Material.DIRT, 3));
            is(start + 500, balance(this.money, player));

            go(player, this.home);
            isTrue(opensEnderChest(player), "the ender chest stays shut at home");
            isTrue(count(player, Material.DIAMOND) == 5 && count(player, Material.DIRT) == 0, "other items at home");
            go(player, this.away);
            isTrue(count(player, Material.DIRT) == 3, "the items there are gone");
            is(start - 30, balance(this.money.of(player.id()), player));
        }
    }

    private void hasItsOwnBank() throws Exception {
        MoneyService main = this.database.modules().get(2).getService();
        MoneyService there = main.in(this.mode);
        UUID anna = UUID.randomUUID();
        await(main.deposit(anna, 100, "test"));
        await(there.deposit(anna, 40, "test"));
        await(main.toBank(anna, 60));
        await(there.toBank(anna, 15));
        is(40, await(main.balance(anna)));
        is(60, await(main.onBank(anna)));
        is(25, await(there.balance(anna)));
        is(15, await(there.onBank(anna)));
        isTrue(!await(there.fromBank(anna, 16)).isDone(), "money of the other bank");
        is(
                1,
                this.database.number("SELECT COUNT(*) FROM money_wallets WHERE playerUuid = '" + anna
                        + "' AND scope = 'server:one/" + ID + "' AND balance = 25"));
        is(
                1,
                this.database.number("SELECT COUNT(*) FROM money_accounts WHERE playerUuid = '" + anna
                        + "' AND scope = 'group:bank/" + ID + "' AND balance = 15"));
        await(main.open(anna, "ModeBank"));
        await(there.open(anna, "ModeBank"));
        is(100, top(main, anna));
        is(40, top(there, anna));
    }

    /** Rows as the version before wrote them: without a mode. */
    private void keepsWhatWasThere() throws Exception {
        String scope = this.core.getCoreConfig().getDataScopes().key(DataKind.BANK);
        UUID number = UUID.randomUUID();
        try (TestPlayer player = TestPlayer.joined(this.test, "ModeBefore")) {
            settled(player);
            execute("INSERT INTO money_coins (coinNumber, amount, reason, server, created) VALUES ('" + number
                    + "', 70, 'loot', 'test', NOW())");
            execute("UPDATE money_accounts SET balance = 1234 WHERE scope = '" + scope + "' AND playerUuid = '"
                    + player.id() + "'");
            is(1234, balance(this.money, player));
            go(player, this.away);
            isTrue(balance(this.money.of(player.id()), player) < 1234, "the old money is here, too");
            hold(player, coin(number));
            click(player);
            TimeUnit.MILLISECONDS.sleep(500);
            isTrue(heldCoin(player) != null, "paid in the wrong mode");
            go(player, this.home);
            hold(player, coin(number));
            click(player);
            eventually(() -> balance(this.money, player) == 1304, "the old item was not paid");
        }
    }

    private void paysWhereItBegan() throws Exception {
        try (TestPlayer payer = TestPlayer.joined(this.test, "ModePayer");
                TestPlayer receiver = TestPlayer.joined(this.test, "ModeReceiver")) {
            settled(payer);
            settled(receiver);
            // The receiver is already elsewhere
            go(receiver, this.away);
            settled(receiver);
            await(this.money.deposit(payer.id(), 300, "test"));
            long payerThere = balance(this.money.in(this.mode), payer);
            long receiverThere = balance(this.money.of(receiver.id()), receiver);
            long receiverMain = balance(this.money, receiver);
            long payerMain = balance(this.money, payer);
            try (Lock lock = new Lock(payer.id())) {
                payer.act(() ->
                        this.command.execute(payer.player(), "coins", new String[] {"pay", "ModeReceiver", "120"}));
                go(payer, this.away);
                is(0, log("payer = '" + payer.id() + "' AND reason = 'pay'"));
            }
            eventually(() -> log("payer = '" + payer.id() + "' AND reason = 'pay'") == 1, "not paid");
            is(payerMain - 120, balance(this.money, payer));
            is(receiverMain + 120, balance(this.money, receiver));
            is(receiverThere, balance(this.money.in(this.mode), receiver));
            settled(payer);
            isTrue(balance(this.money.in(this.mode), payer) >= payerThere, "paid with the wrong money");
            is(1, log("payer = '" + payer.id() + "' AND reason = 'pay' AND playMode IS NULL"));
        }
    }

    private void takesItBack() throws Exception {
        try (TestPlayer player = TestPlayer.joined(this.test, "ModeTakesBack")) {
            settled(player);
            long before = balance(this.money, player);
            try (Lock lock = new Lock(player.id())) {
                player.act(() -> this.command.execute(player.player(), "coins", new String[] {"withdraw", "40"}));
                go(player, this.away);
            }
            eventually(
                    () -> log("receiver = '" + player.id() + "' AND reason = 'coin return' AND playMode IS NULL") == 1,
                    "not given back");
            is(before, balance(this.money, player));
            isTrue(player.act(() -> player.player().getInventory().isEmpty()), "has the item in the other mode");
        }
    }

    private void paysItemsInTheirMode() throws Exception {
        try (TestPlayer player = TestPlayer.joined(this.test, "ModeItem")) {
            settled(player);
            go(player, this.away);
            settled(player);
            MoneyService there = this.money.of(player.id());
            long before = balance(there, player);
            hold(player, await(this.coins.issue(25, "test")));
            click(player);
            TimeUnit.MILLISECONDS.sleep(500);
            isTrue(heldCoin(player) != null, "an item of the main mode is gone");
            is(before, balance(there, player));

            hold(player, await(this.coins.in(this.mode).issue(35, "test")));
            click(player);
            eventually(() -> balance(there, player) == before + 35, "the own item was not paid");
            eventually(() -> heldCoin(player) == null, "the item is still there");

            // For the main mode, but he is not there
            isTrue(
                    await(this.coins.give(player.player(), 10, "test")) == CoinItems.Outcome.ACCOUNT,
                    "got an item he cannot use");
            isTrue(
                    await(this.coins.in(this.mode).give(player.player(), 10, "test")) == CoinItems.Outcome.ITEM,
                    "no item of his mode");
        }
    }

    private void countsForItself() throws Exception {
        try (TestPlayer player = TestPlayer.joined(this.test, "ModeTop")) {
            settled(player);
            go(player, this.away);
            settled(player);
            await(this.money.set(player.id(), 7_000, "test"));
            await(this.money.of(player.id()).set(player.id(), 9_000, "test"));
            is(7_000, top(this.money, player.id()));
            is(9_000, top(this.money.in(this.mode), player.id()));
            Economy vault = Bukkit.getServicesManager().load(Economy.class);
            is(9_000, player.act(() -> (long) vault.getBalance(player.player())));
            is(7_000, player.act(() -> (long) vault.getBalance(player.player(), this.home.getName())));
            isTrue(player.act(() -> vault.withdrawPlayer(player.player(), 1_000).transactionSuccess()), "refused");
            is(8_000, balance(this.money.in(this.mode), player));
            is(7_000, balance(this.money, player));
        }
    }
    // endregion

    // region Helpers
    /** Nobody can book for a player until it is closed. */
    private final class Lock implements AutoCloseable {

        private final CountDownLatch release = new CountDownLatch(1);
        private final CompletableFuture<Object> held;

        private Lock(UUID player) throws Exception {
            CountDownLatch locked = new CountDownLatch(1);
            this.held = ModeChecks.this
                    .core
                    .getDatabases()
                    .getPlayerDatabase()
                    .supplyAsync("lock an account", session -> {
                        session.createNativeQuery(
                                        "SELECT balance FROM money_accounts WHERE playerUuid = '" + player
                                                + "' FOR UPDATE",
                                        Long.class)
                                .getResultList();
                        locked.countDown();
                        try {
                            return this.release.await(20, TimeUnit.SECONDS);
                        } catch (InterruptedException ex) {
                            throw new IllegalStateException(ex);
                        }
                    });
            isTrue(locked.await(10, TimeUnit.SECONDS), "no lock");
        }

        @Override
        public void close() throws Exception {
            this.release.countDown();
            await(this.held);
        }
    }

    private void go(TestPlayer player, World world) throws Exception {
        player.teleport(world);
        PlayMode wanted = this.modes.of(world);
        eventually(() -> this.modes.of(player.id()).equals(wanted), "not in the mode " + wanted);
    }

    /** Until he has the start money of the mode he is in, which would come in between otherwise. */
    private void settled(TestPlayer player) throws Exception {
        String mode = this.modes.of(player.id()).stored();
        String where = mode == null ? "playMode IS NULL" : "playMode = '" + mode + "'";
        eventually(
                () -> log("receiver = '" + player.id() + "' AND reason IN ('start', 'daily') AND " + where) == 2,
                "no start money");
    }

    private long balance(MoneyService money, TestPlayer player) throws Exception {
        return await(money.balance(player.id()));
    }

    private static long top(MoneyService money, UUID player) throws Exception {
        return await(money.top(1000)).stream()
                .filter(account -> account.player().equals(player))
                .mapToLong(Account::balance)
                .sum();
    }

    private long log(String where) throws Exception {
        return this.database.number("SELECT COUNT(*) FROM money_log WHERE " + where);
    }

    private void execute(String sql) throws Exception {
        await(this.core
                .getDatabases()
                .getPlayerDatabase()
                .supplyAsync(
                        "prepare",
                        session -> session.createNativeMutationQuery(sql).executeUpdate()));
    }

    private static void is(long expected, long actual) {
        isTrue(expected == actual, "expected " + expected + ", was " + actual);
    }

    private static void give(TestPlayer player, ItemStack item) throws Exception {
        player.act(() -> player.player().getInventory().addItem(item));
    }

    private static int count(TestPlayer player, Material material) throws Exception {
        return player.act(() -> player.player().getInventory().all(material).values().stream()
                .mapToInt(ItemStack::getAmount)
                .sum());
    }

    private static boolean opensEnderChest(TestPlayer player) throws Exception {
        return player.act(() -> {
            boolean opened = player.player().openInventory(player.player().getEnderChest()) != null;
            player.player().closeInventory();
            return opened;
        });
    }

    private static ItemStack coin(UUID number) {
        ItemStack item = ItemStack.of(Material.GOLD_NUGGET);
        item.editMeta(
                meta -> meta.getPersistentDataContainer().set(COIN, PersistentDataType.STRING, number.toString()));
        return item;
    }

    private static void hold(TestPlayer player, ItemStack item) throws Exception {
        player.act(() -> {
            player.player().getInventory().setItemInMainHand(item);
            return true;
        });
    }

    private static @Nullable String heldCoin(TestPlayer player) throws Exception {
        return player.act(() -> player.player()
                .getInventory()
                .getItemInMainHand()
                .getPersistentDataContainer()
                .get(COIN, PersistentDataType.STRING));
    }

    private static void click(TestPlayer player) throws Exception {
        player.act(() -> new PlayerInteractEvent(
                        player.player(),
                        Action.RIGHT_CLICK_AIR,
                        player.player().getInventory().getItemInMainHand(),
                        null,
                        BlockFace.SELF,
                        EquipmentSlot.HAND)
                .callEvent());
    }
    // endregion
}
