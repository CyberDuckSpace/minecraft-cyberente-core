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
import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.npc.ClickNpcListener;
import de.datenente.cyberente.npc.ClickNpcs;
import de.datenente.cyberente.npc.NpcLook;
import de.datenente.cyberente.platform.AfkState;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.TimeFormat;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

/** Puts the money together. Only created if it is switched on, so otherwise there are no tables and no commands. */
public final class MoneyModule implements Listener {

    private static final long MINUTE_TICKS = 20L * 60L;

    private static final String BANK_NPC_MARK = "bank_npc";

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

    /**
     * Opens the database, blocks until connected or failed.
     *
     * @param sharedDatabase see {@link Databases#openShared}
     * @param server name of this server, for the log and the wallets
     */
    public MoneyModule(
            Plugin plugin,
            Databases databases,
            String sharedDatabase,
            String server,
            MoneySettings settings,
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
        if (settings.bank() && server.equals(DEFAULT_SERVER)) {
            plugin.getLogger()
                    .warning("money.bank is on, but network.server in CyberEnte-Core/config.json is still \""
                            + DEFAULT_SERVER + "\": servers with the same name share their money.");
        }
        this.earnings = new MoneyEarnings(this.service, database, server, Clock.system(TimeFormat.ZONE), this::tell);
    }

    /** Only while {@code plugin} is being enabled: Paper does not take commands later. */
    public void start(Plugin plugin, Databases databases) {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        this.scheduler.runGlobalTimer(task -> this.minute(), MINUTE_TICKS, MINUTE_TICKS);
        AccountLookup accounts = new AccountLookup(this.service, databases.getPlayerDatabase());
        List<Command> all = new ArrayList<>(List.of(
                new MoneyCommand(plugin.getLogger(), this.service, accounts, this.names, this.messages),
                new PayCommand(this.service, accounts, this::tell, this.messages)));
        NpcLook banker =
                new NpcLook(this.messages.text("bank.npc.name"), this.messages.text("bank.npc.description"), null);
        ClickNpcs npcs = new ClickNpcs(this.scheduler, BANK_NPC_MARK, job -> banker);
        BankMenu bank = new BankMenu(this.service, this.scheduler, this.dialogs, this.messages);
        // Also without a bank: the NPCs then say so
        plugin.getServer()
                .getPluginManager()
                .registerEvents(new ClickNpcListener(npcs, (player, job) -> bank.click(player)), plugin);
        if (this.service.getSettings().bank()) all.add(new BankCommand(bank, npcs, this.messages));
        this.commands = List.copyOf(all);
        plugin.getLifecycleManager()
                .registerEventHandler(
                        LifecycleEvents.COMMANDS,
                        event -> BrigadierCommands.register(event.registrar(), this.commands));
        if (plugin.getServer().getPluginManager().getPlugin(VaultLink.PLUGIN) != null) {
            VaultLink.register(plugin, this.service);
        }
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
