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

import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.LegacyTables;
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModeChangeEvent;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.npc.Npcs;
import de.datenente.cyberente.platform.AfkState;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.TimeFormat;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/** Puts the money together. Only created if it is switched on, so otherwise there are no tables and no commands. */
public final class MoneyModule implements Listener {

    private static final long MINUTE_TICKS = 20L * 60L;

    @Getter
    private final MoneyService service;

    /** Empty before {@link #start}. */
    @Getter
    private List<Command> commands = List.of();

    private final TaskScheduler scheduler;
    private final Messages messages;
    private final AfkState afkState;
    private final PlayerNames names;
    private final PlayModes modes;
    /** Of each mode somebody was in. */
    private final Map<PlayMode, MoneyEarnings> earnings = new ConcurrentHashMap<>();

    private final String server;
    private final Menus menus;
    private final CoinStack coinStack;
    private final CoinItems coins;
    private final MoneyHistory history;
    /** Whether new items with money are made; those that exist can always be paid in. */
    private final boolean makesCoins;

    /**
     * Opens the database, blocks until connected or failed.
     *
     * @param sharedDatabase see {@link Databases#openShared}
     * @param server name of this server, for the log and the coin items
     * @param scopes keys of the wallets and the bank of this server, in the main mode
     * @param makesCoins whether money can become an item
     * @param modes each has its own money
     */
    public MoneyModule(
            Plugin plugin,
            Databases databases,
            String sharedDatabase,
            String server,
            MoneyScopes scopes,
            MoneySettings settings,
            boolean makesCoins,
            TaskScheduler scheduler,
            Messages messages,
            Menus menus,
            AfkState afkState,
            PlayerNames names,
            PlayModes modes) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.menus = menus;
        this.afkState = afkState;
        this.names = names;
        this.modes = modes;
        this.server = server;
        PluginDatabase shared = databases.openShared(sharedDatabase, plugin, MoneyDatabase.entities(settings.bank()));
        carryOverBank(shared, scopes);
        this.service = new MoneyModes(shared, server, scopes, settings, modes).in(PlayMode.MAIN);
        this.makesCoins = makesCoins;
        this.history = new MoneyHistory(shared);
        this.coinStack = new CoinStack(settings, messages);
        CoinDatabase coinDatabase = new CoinDatabase(shared, server, scopes, settings.bank());
        this.coins = new CoinItems(coinDatabase, this.service, this.coinStack, scheduler);
    }

    private MoneyEarnings earnings(PlayMode mode) {
        return this.earnings.computeIfAbsent(mode, this::createEarnings);
    }

    private MoneyEarnings createEarnings(PlayMode mode) {
        MoneyService money = this.service.in(mode);
        return new MoneyEarnings(money, money.database(), this.server, Clock.system(TimeFormat.ZONE), this::tell);
    }

    /** The bank of before ADR-074 goes to the key of the bank of the first server that starts with this version. */
    private static void carryOverBank(PluginDatabase database, MoneyScopes scopes) {
        database.getHibernateConnection()
                .carryOver(
                        Purse.ACCOUNTS,
                        session -> session.createNativeMutationQuery(
                                        "INSERT INTO money_accounts (scope, playerUuid, name, balance, revision, playMinutes, seen)"
                                                + " SELECT :scope, playerUuid, name, balance, revision, playMinutes, seen FROM "
                                                + LegacyTables.old(Purse.ACCOUNTS))
                                .setParameter("scope", scopes.bank())
                                .executeUpdate());
    }

    public void start(Plugin plugin, Databases databases, Npcs npcs, ExtraItems items) {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        CoinMenu coinMenu = this.startCoins(plugin, items);
        this.scheduler.runGlobalTimer(task -> this.minute(), MINUTE_TICKS, MINUTE_TICKS);
        AccountLookup accounts = new AccountLookup(databases.getPlayerDatabase());
        AccountAnswers answers = new AccountAnswers(accounts, this.messages);
        PayCommand pay = new PayCommand(this.service, answers, this::tell, this.modes, this.messages);
        MoneySettings settings = this.service.getSettings();
        HistoryView view =
                new HistoryView(settings, new BookingTexts(this.names, this.messages), this.modes, this.messages);
        HistoryMenu historyMenu = new HistoryMenu(
                this.history, settings, answers, this.names, view, this.scheduler, this.menus, this.messages);
        HistoryCommand history =
                new HistoryCommand(this.history, this.service, answers, this.names, view, historyMenu, this.messages);
        CoinAdmin admin = new CoinAdmin(plugin.getLogger(), this.service, answers, this.messages);
        List<Command> all = new ArrayList<>(List.of(
                new CoinsCommand(this.service, answers, this.names, pay, history, admin, coinMenu, this.messages),
                pay));
        BankMenu bank = new BankMenu(this.service, this.scheduler, this.menus, historyMenu, coinMenu, this.messages);
        // Also without a bank: the NPCs then say so
        npcs.register(new BankNpc(bank, this.messages));
        if (settings.bank()) all.add(new BankCommand(bank, this.messages));
        this.commands = List.copyOf(all);
        if (plugin.getServer().getPluginManager().getPlugin(VaultLink.PLUGIN) != null) {
            VaultLink.register(plugin, this.service);
        }
    }

    /** @return null if no new items are made */
    private @Nullable CoinMenu startCoins(Plugin plugin, ExtraItems items) {
        CoinDesk desk = new CoinDesk(this.coins, this.service, this.modes, this.scheduler, this.messages);
        plugin.getServer().getPluginManager().registerEvents(new CoinListener(desk, this.messages), plugin);
        if (!this.makesCoins) return null;
        CoinGift gift = new CoinGift(this.coins, this.modes, this.coinStack, plugin.getLogger(), this.messages);
        items.addHandOut(CoinGift.ID, () -> true, CoinGift.choices(), gift);
        return new CoinMenu(desk, this.service, this.scheduler, this.menus, this.messages);
    }

    /** Money as an item; empty if no new ones are made. */
    public Optional<CoinItems> getCoins() {
        return this.makesCoins ? Optional.of(this.coins) : Optional.empty();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        greet(event.getPlayer(), this.modes.of(event.getPlayer()));
    }

    @EventHandler
    public void onModeChange(PlayModeChangeEvent event) {
        earnings(event.getFrom()).left(event.getPlayer().getUniqueId());
        greet(event.getPlayer(), event.getTo());
    }

    private void greet(Player player, PlayMode mode) {
        earnings(mode).greet(player.getUniqueId(), player.getName());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.earnings
                .values()
                .forEach(earnings -> earnings.left(event.getPlayer().getUniqueId()));
    }

    private void minute() {
        Map<PlayMode, List<UUID>> online = new HashMap<>();
        Map<PlayMode, Map<UUID, String>> active = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayMode mode = this.modes.of(player);
            online.computeIfAbsent(mode, key -> new ArrayList<>()).add(player.getUniqueId());
            if (this.afkState.isAfk(player)) continue;
            active.computeIfAbsent(mode, key -> new HashMap<>()).put(player.getUniqueId(), player.getName());
        }
        online.keySet().forEach(this::earnings);
        // Also those nobody is in any more: they forget who was
        this.earnings.forEach((mode, earnings) ->
                earnings.minute(online.getOrDefault(mode, List.of()), active.getOrDefault(mode, Map.of())));
    }

    /** From any thread. */
    private void tell(UUID player, String messageKey, Object... values) {
        this.scheduler.runGlobal(() -> {
            Player online = Bukkit.getPlayer(player);
            if (online != null) this.messages.send(online, messageKey, values);
        });
    }
}
