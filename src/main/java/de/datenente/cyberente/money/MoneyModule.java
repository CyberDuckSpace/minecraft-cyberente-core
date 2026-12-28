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

import de.datenente.cyberente.commands.brigadier.BrigadierCommands;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.npc.Npcs;
import de.datenente.cyberente.platform.AfkState;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.TimeFormat;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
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

    /** Name of a server nobody has named yet. */
    private static final String DEFAULT_SERVER = "server";

    @Getter
    private final MoneyService service;

    /** Empty before {@link #start}. */
    @Getter
    private List<Command> commands = List.of();

    private final TaskScheduler scheduler;
    private final Messages messages;
    private final AfkState afkState;
    private final PlayerNames names;
    private final MoneyEarnings earnings;
    private final MenuDialogs dialogs;
    private final CoinStack coinStack;
    private final CoinItems coins;
    private final MoneyHistory history;
    /** Whether new items with money are made; those that exist can always be paid in. */
    private final boolean makesCoins;

    /**
     * Opens the database, blocks until connected or failed.
     *
     * @param sharedDatabase see {@link Databases#openShared}
     * @param server name of this server, for the log and the wallets
     * @param makesCoins whether money can become an item
     */
    public MoneyModule(
            Plugin plugin,
            Databases databases,
            String sharedDatabase,
            String server,
            MoneySettings settings,
            boolean makesCoins,
            TaskScheduler scheduler,
            Messages messages,
            MenuDialogs dialogs,
            AfkState afkState,
            PlayerNames names) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.dialogs = dialogs;
        this.afkState = afkState;
        this.names = names;
        PluginDatabase shared = databases.openShared(sharedDatabase, plugin, MoneyDatabase.entities(settings.bank()));
        MoneyDatabase database = new MoneyDatabase(shared, server, settings.bank());
        this.service = new MoneyService(database, settings);
        this.makesCoins = makesCoins;
        this.history = new MoneyHistory(shared);
        this.coinStack = new CoinStack(settings, messages);
        CoinDatabase coinDatabase = new CoinDatabase(shared, server, settings.bank());
        this.coins = new CoinItems(coinDatabase, this.service, this.coinStack, scheduler);
        if (settings.bank() && server.equals(DEFAULT_SERVER)) {
            plugin.getLogger()
                    .warning("money.bank is on, but network.server in CyberEnte-Core/config.json is still \""
                            + DEFAULT_SERVER + "\": servers with the same name share their money.");
        }
        this.earnings = new MoneyEarnings(this.service, database, server, Clock.system(TimeFormat.ZONE), this::tell);
    }

    /** Only while {@code plugin} is being enabled: Paper does not take commands later. */
    public void start(Plugin plugin, Databases databases, Npcs npcs, ExtraItems items) {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        CoinMenu coinMenu = this.startCoins(plugin, items);
        this.scheduler.runGlobalTimer(task -> this.minute(), MINUTE_TICKS, MINUTE_TICKS);
        AccountLookup accounts = new AccountLookup(this.service, databases.getPlayerDatabase());
        AccountAnswers answers = new AccountAnswers(accounts, this.messages);
        PayCommand pay = new PayCommand(this.service, answers, this::tell, this.messages);
        MoneySettings settings = this.service.getSettings();
        HistoryView view = new HistoryView(settings, new BookingTexts(this.names, this.messages), this.messages);
        HistoryCommand history = new HistoryCommand(this.history, settings, answers, this.names, view, this.messages);
        CoinAdmin admin = new CoinAdmin(plugin.getLogger(), this.service, answers, this.messages);
        List<Command> all = new ArrayList<>(List.of(
                new CoinsCommand(this.service, answers, this.names, pay, history, admin, coinMenu, this.messages),
                pay));
        BankMenu bank =
                new BankMenu(this.service, this.scheduler, this.dialogs.menus(), history, coinMenu, this.messages);
        // Also without a bank: the NPCs then say so
        npcs.register(new BankNpc(bank, this.messages));
        if (settings.bank()) all.add(new BankCommand(bank, this.messages));
        this.commands = List.copyOf(all);
        plugin.getLifecycleManager()
                .registerEventHandler(
                        LifecycleEvents.COMMANDS,
                        event -> BrigadierCommands.register(event.registrar(), this.commands));
        if (plugin.getServer().getPluginManager().getPlugin(VaultLink.PLUGIN) != null) {
            VaultLink.register(plugin, this.service);
        }
    }

    /** @return null if no new items are made */
    private @Nullable CoinMenu startCoins(Plugin plugin, ExtraItems items) {
        CoinDesk desk = new CoinDesk(this.coins, this.service, this.scheduler, this.messages);
        plugin.getServer().getPluginManager().registerEvents(new CoinListener(desk, this.messages), plugin);
        if (!this.makesCoins) return null;
        CoinGift gift = new CoinGift(this.coins, this.coinStack, plugin.getLogger(), this.messages);
        items.addHandOut(CoinGift.ID, () -> true, CoinGift.choices(), gift);
        return new CoinMenu(desk, this.service, this.scheduler, this.dialogs.menus(), this.messages);
    }

    /** Money as an item; empty if no new ones are made. */
    public Optional<CoinItems> getCoins() {
        return this.makesCoins ? Optional.of(this.coins) : Optional.empty();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        this.earnings.greet(event.getPlayer().getUniqueId(), event.getPlayer().getName());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.earnings.left(event.getPlayer().getUniqueId());
    }

    private void minute() {
        List<UUID> online = new ArrayList<>();
        Map<UUID, String> active = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            online.add(player.getUniqueId());
            if (!this.afkState.isAfk(player)) active.put(player.getUniqueId(), player.getName());
        }
        this.earnings.minute(online, active);
    }

    /** From any thread. */
    private void tell(UUID player, String messageKey, Object... values) {
        this.scheduler.runGlobal(() -> {
            Player online = Bukkit.getPlayer(player);
            if (online != null) this.messages.send(online, messageKey, values);
        });
    }
}
