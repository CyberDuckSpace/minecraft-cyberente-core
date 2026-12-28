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
package de.datenente.cyberente.party;

import de.datenente.cyberente.commands.brigadier.BrigadierCommands;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.menu.MenuButton;
import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * The parties of all servers, for other plugins. They are in the shared database; every server has all of them in memory,
 * so questions are answered at once and from any thread. A change on another server arrives within a second.
 */
public final class Parties {

    /** For {@code /party} and {@code /pc}. */
    public static final String PERMISSION = "cyberente.party";

    private static final Duration PERIOD = Duration.ofMillis(500);

    /** Without other servers only old invitations and players are left to find. */
    private static final Duration PERIOD_ALONE = Duration.ofSeconds(5);

    private final Plugin plugin;
    private final Logger logger;
    private final Network network;
    private final TaskScheduler scheduler;
    private final Messages messages;

    private final PluginDatabase database;
    private final PartyBook book = new PartyBook();
    private final PartyLink link;
    private final PartyActions actions;
    private final PartyMenu menu;
    private final PartyDisplay display;
    private final AtomicBoolean running = new AtomicBoolean();

    private final List<PartyListener> listeners = new CopyOnWriteArrayList<>();
    private final List<JoinWarning> joinWarnings = new CopyOnWriteArrayList<>();

    /** For the help of CyberEnte. */
    @Getter
    private final List<Command> commands;

    /**
     * Opens the database, blocks until connected or failed.
     *
     * @param sharedDatabase see {@link Databases#openShared}
     */
    public Parties(
            Plugin plugin,
            Databases databases,
            String sharedDatabase,
            Network network,
            TaskScheduler scheduler,
            Messages messages,
            MenuDialogs dialogs,
            BedrockPlayers bedrockPlayers,
            PlayerNames names) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.network = network;
        this.scheduler = scheduler;
        this.messages = messages;
        this.database = databases.openShared(sharedDatabase, plugin, PartyTables.ENTITIES);
        PartyTransactions transactions = new PartyTransactions(this.database.getHibernateConnection());
        PartyTables tables = new PartyTables();
        PartyChanges changes = new PartyChanges(tables);
        Whereabouts whereabouts = new Whereabouts(network);
        this.link =
                new PartyLink(this.logger, transactions, tables, changes, this.book, whereabouts::online, this::tell);
        this.actions =
                new PartyActions(this.logger, transactions, this.database.getExecutor(), changes, this.link::run);
        PartyControl control = new PartyControl(
                this, this.book, this.actions, whereabouts, this::warnings, bedrockPlayers, scheduler, names, messages);
        this.menu = new PartyMenu(this.book, this.actions, control, whereabouts, network, dialogs, names, messages);
        this.display = new PartyDisplay(this.book, network, bedrockPlayers, this.menu, scheduler, names, messages);
        this.commands = List.of(
                new PartyCommand(this.book, this.actions, control, this.menu, whereabouts, messages),
                new PartyChatCommand(control, messages));
    }

    // region Lifecycle
    /** In {@code onEnable}: Paper only takes commands then. */
    public void start() {
        Bukkit.getPluginManager().registerEvents(new PartyProtection(this.book), this.plugin);
        PartyTravel travel = new PartyTravel(this.network, this.book, this.actions, this.scheduler, this.messages);
        this.network.onSwitch(travel::switched);
        this.plugin
                .getLifecycleManager()
                .registerEventHandler(
                        LifecycleEvents.COMMANDS,
                        event -> BrigadierCommands.register(event.registrar(), this.commands));
        this.scheduler.runAsyncTimer(
                task -> submitRun(), Duration.ZERO, this.network.isEnabled() ? PERIOD : PERIOD_ALONE);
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

    public void stop() {
        this.link.stop();
        this.database.close();
    }
    // endregion

    // region For other plugins
    /** Whether the parties are current. If not (no database), the last known ones are still there. */
    public boolean isReady() {
        return this.link.isReady();
    }

    /** The party of a player, who may be offline or on another server. */
    public Optional<Party> of(UUID player) {
        return this.book.of(player);
    }

    public Optional<Party> find(UUID party) {
        return this.book.party(party);
    }

    public void addListener(PartyListener listener) {
        this.listeners.add(listener);
    }

    /** Asked before a player joins a party. */
    public void addJoinWarning(JoinWarning warning) {
        this.joinWarnings.add(warning);
    }

    /** Changes parties. */
    public PartyActions actions() {
        return this.actions;
    }

    /** On the player's thread. */
    public void openMenu(Player player) {
        this.menu.open(player);
    }

    /** Opens the menu, for a menu of another plugin. */
    public MenuButton menuButton() {
        return new MenuButton(
                this.messages.text("party.menu.title"), PERMISSION, () -> true, Material.CAKE, this::openMenu);
    }
    // endregion

    private List<Component> warnings(Player player) {
        return this.joinWarnings.stream()
                .map(warning -> warning.warning(player))
                .flatMap(Optional::stream)
                .toList();
    }

    /** On a database thread, one after the other. */
    private void tell(List<PartyEvent> events, Map<UUID, PartyChange> changes) {
        this.display.show(events, changes);
        if (changes.isEmpty() || this.listeners.isEmpty()) return;
        Map<UUID, Set<UUID>> gone = events.stream()
                .filter(PartyEvent::isGone)
                .collect(Collectors.groupingBy(
                        PartyEvent::party,
                        Collectors.mapping(event -> event.target().id(), Collectors.toSet())));
        this.scheduler.runGlobal(() -> changes.forEach((party, change) -> {
            for (PartyListener listener : this.listeners) tell(listener, change, gone.getOrDefault(party, Set.of()));
        }));
    }

    /** A broken listener does not keep the others from hearing it. */
    private void tell(PartyListener listener, PartyChange change, Set<UUID> gone) {
        try {
            change.tell(listener, gone);
        } catch (RuntimeException ex) {
            this.logger.log(Level.SEVERE, "A plugin failed to handle a change of a party", ex);
        }
    }
}
