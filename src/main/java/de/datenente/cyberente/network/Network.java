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
package de.datenente.cyberente.network;

import de.datenente.cyberente.commands.brigadier.BrigadierCommands;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.hibernate.mappings.SQLNetworkMessage;
import de.datenente.cyberente.hibernate.mappings.SQLNetworkServer;
import de.datenente.cyberente.menu.MenuButton;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.npc.Npcs;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * Connects the servers that share a database: server list, chat and switching between them. Off unless
 * {@code network.enabled} is set in {@code config.json}; then only the NPCs answer, saying that it is off.
 */
public final class Network {

    /** For the command and the menu. The NPCs work for everyone: an admin put them there for the players. */
    public static final String PERMISSION = "cyberente.server";

    /** How long a message waits at most on each side. */
    private static final Duration RUN_PERIOD = Duration.ofMillis(500);

    private final Plugin plugin;
    private final Logger logger;
    private final NetworkSettings settings;
    private final TaskScheduler scheduler;
    private final Messages messages;
    private final PlayerNames names;

    private final @Nullable PluginDatabase database;
    private final @Nullable NetworkLink link;
    private final Outbox outbox = new Outbox(System::nanoTime);
    private final ServerSwitch serverSwitch;
    private final ServerMenu menu;
    private final AtomicBoolean running = new AtomicBoolean();

    /** Empty while the network is off. */
    @Getter
    private List<Command> commands = List.of();

    private volatile Predicate<Player> hidden = player -> false;
    private volatile boolean movesBedrock;
    private volatile Consumer<Player> onArrival = player -> {};
    private volatile Consumer<List<NetworkServer>> onServers = servers -> {};
    /** Problems of {@link SyncCheck} that are logged already. */
    private final Set<String> syncProblems = ConcurrentHashMap.newKeySet();

    private volatile BiConsumer<Player, String> onSwitch = (player, server) -> {};

    /**
     * Connects to the shared database if the network is on.
     *
     * @param sharedDatabase its name, see {@link Databases#openShared}
     */
    public Network(
            Plugin plugin,
            NetworkSettings settings,
            Databases databases,
            String sharedDatabase,
            TaskScheduler scheduler,
            Messages messages,
            Menus menus,
            BedrockPlayers bedrockPlayers,
            PlayerNames names) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.settings = settings;
        this.scheduler = scheduler;
        this.messages = messages;
        this.names = names;
        if (settings.enabled()) {
            this.database =
                    databases.openShared(sharedDatabase, plugin, SQLNetworkServer.class, SQLNetworkMessage.class);
            this.link = new NetworkLink(
                    this.logger,
                    settings,
                    this.database.getHibernateConnection(),
                    new NetworkDatabase(settings, UUID.randomUUID().toString()),
                    this.outbox,
                    this::localServer,
                    new MessageDisplay(scheduler, messages)::show,
                    this::listed);
        } else {
            this.database = null;
            this.link = null;
        }
        this.serverSwitch = new ServerSwitch(
                settings,
                this.link,
                bedrockPlayers,
                () -> this.movesBedrock,
                messages,
                new SwitchEffect(scheduler),
                (player, server) -> this.onSwitch.accept(player, server));
        this.menu = new ServerMenu(this, menus, names, messages);
        if (settings.enabled()) warnAboutSettings(sharedDatabase);
    }

    private void warnAboutSettings(String sharedDatabase) {
        if (sharedDatabase.isBlank()) {
            this.logger.warning(
                    "network.database in CyberEnte-Core/config.json is empty: only servers that use the same database in"
                            + " mysql.json see each other, and those overwrite each other's data.");
        }
        if (!this.settings.switching()) return;
        if (!this.settings.java().isSet()) {
            this.logger.warning(
                    "network.host in CyberEnte-Core/config.json is empty: nobody can switch to this server.");
        }
        if (!Bukkit.getServer().isAcceptingTransfers()) {
            this.logger.warning(
                    "accepts-transfers=false in server.properties: nobody can switch to this server. Set it to true.");
        }
    }

    // region Lifecycle
    /** In {@code onEnable}: Paper only takes commands then. */
    public void start(Npcs npcs) {
        npcs.register(new ServerGuide(this, this.messages));
        if (this.link == null) return;
        Bukkit.getPluginManager()
                .registerEvents(
                        new NetworkListener(this.logger, this.settings, this.link, this.outbox, this::joined),
                        this.plugin);
        this.commands =
                List.of(new ServerCommand(this, new ServerList(this, this.names, this.messages), this.messages));
        this.plugin
                .getLifecycleManager()
                .registerEventHandler(
                        LifecycleEvents.COMMANDS,
                        event -> BrigadierCommands.register(event.registrar(), this.commands));
        // The first tick is after the start: nobody can join before, and Geyser is there
        this.scheduler.runGlobalLater(
                () -> {
                    listenToGeyser();
                    this.scheduler.runAsyncTimer(handle -> submitRun(), Duration.ZERO, RUN_PERIOD);
                },
                1);
    }

    private void listenToGeyser() {
        if (!this.settings.switching() || !Bukkit.getPluginManager().isPluginEnabled(BedrockPlayers.GEYSER_PLUGIN))
            return;
        try {
            GeyserTransfers.listen(this.plugin, this::servers);
            this.movesBedrock = true;
        } catch (RuntimeException | LinkageError ex) {
            this.logger.log(Level.WARNING, "Bedrock players cannot switch servers, Geyser is too old or broken", ex);
        }
    }

    /** One run at a time: a slow database must not pile them up. */
    private void submitRun() {
        if (!this.running.compareAndSet(false, true)) return;
        try {
            this.database.getExecutor().execute(() -> {
                try {
                    this.link.run();
                } finally {
                    this.running.set(false);
                }
            });
        } catch (RejectedExecutionException ex) {
            this.logger.fine("The database is closed already.");
        }
    }

    /** Marks this server as offline and closes the connection. */
    public void stop() {
        if (this.link == null) return;
        try {
            this.database.getExecutor().execute(this.link::stop);
        } catch (RejectedExecutionException ex) {
            this.logger.fine("The database is closed already.");
        }
        this.database.close();
    }
    // endregion

    // region For other plugins
    public boolean isEnabled() {
        return this.settings.enabled();
    }

    /** Whether this server is connected and {@link #servers()} is current. */
    public boolean isReady() {
        return this.link != null && this.link.isReady();
    }

    /** Name of this server. */
    public String serverName() {
        return this.settings.server();
    }

    /** The name of this server as players see it, for example CyberEnte or Space. */
    public String shownName() {
        return ServerNames.shown(this.settings.server());
    }

    /** All servers with their players, this one included, by name. From memory, some seconds old. */
    public List<NetworkServer> servers() {
        return this.link == null ? List.of() : this.link.servers();
    }

    /**
     * Players the other servers must not see (vanish): they are missing in the list and the number of players.
     *
     * @param hidden asked from any thread
     */
    public void hidePlayers(Predicate<Player> hidden) {
        this.hidden = hidden;
    }

    /** After a player was hidden or shown: tells the other servers at once. */
    public void refreshPlayers() {
        if (this.link != null) this.link.playersChanged();
    }

    /** Runs on a thread of the database each time the list of servers is read. */
    public void onServers(Consumer<List<NetworkServer>> action) {
        this.onServers = action;
    }

    private void listed(List<NetworkServer> servers) {
        for (String problem : SyncCheck.problems(this.settings, servers)) {
            if (this.syncProblems.add(problem)) this.logger.warning("network.server.sync: " + problem);
        }
        this.onServers.accept(servers);
    }

    /**
     * What happens with players who come from another server. Without it they stand where they were last.
     *
     * @param action called on the player's thread, one tick after the join
     */
    public void onArrival(Consumer<Player> action) {
        this.onArrival = action;
    }

    /** On join: whether the player comes from another server of the network. */
    private void joined(Player player) {
        boolean arrived = this.link.cameFromElsewhere(player.getUniqueId()) || player.isTransferred();
        if (arrived) this.scheduler.runOnLater(player, () -> this.onArrival.accept(player), null, 1);
    }

    /** Whether the other servers must not see the player, see {@link #hidePlayers}. */
    public boolean isHidden(Player player) {
        return this.hidden.test(player);
    }

    /** Sends the player to another server or tells him why not. On the player's thread. */
    public void switchTo(Player player, String server) {
        this.serverSwitch.switchTo(player, server);
    }

    /**
     * What happens when a player is on the way to another server, whether by command, menu or NPC. Not for players of
     * {@link #bringAlong}.
     *
     * @param action called on the player's thread, with the name of the server
     */
    public void onSwitch(BiConsumer<Player, String> action) {
        this.onSwitch = action;
    }

    /**
     * Sends a player along with another one, with the same checks and effect as {@link #switchTo}. On the player's
     * thread.
     *
     * @param ahead players who go there at the same time and get their places first
     * @return false if it is not possible; the player was told why
     */
    public boolean bringAlong(Player player, String server, int ahead) {
        return this.serverSwitch.bringAlong(player, server, ahead);
    }

    /** The menu with all servers. On the player's thread. */
    public void openMenu(Player player) {
        this.menu.open(player);
    }

    /** The menu with all servers and their players. On the player's thread. */
    void openList(Player player) {
        this.menu.openList(player);
    }

    /** Opens the menu, for a menu of another plugin; hidden while switching is off. */
    public MenuButton menuButton() {
        return new MenuButton(
                this.messages.text("network.menu.button"),
                PERMISSION,
                this::canSwitch,
                Material.COMPASS,
                this::openMenu);
    }
    // endregion

    /** Whether switching is on at all. */
    boolean canSwitch() {
        return this.settings.enabled() && this.settings.switching();
    }

    private LocalServer localServer() {
        Map<UUID, String> players = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!this.hidden.test(player)) players.put(player.getUniqueId(), player.getName());
        }
        return new LocalServer(Bukkit.getMaxPlayers(), Bukkit.getServer().isAcceptingTransfers(), players);
    }
}
