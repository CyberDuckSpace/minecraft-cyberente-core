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
package de.datenente.cyberente.friends;

import de.datenente.cyberente.commands.brigadier.BrigadierCommands;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.hibernate.SharedState;
import de.datenente.cyberente.hibernate.Transactions;
import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.network.Whereabouts;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.settings.PlayerSettings;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * The friends of all players, for other plugins. They are in the shared database; every server has all of them in memory,
 * so questions are answered at once and from any thread. A change on another server arrives within a second.
 */
public final class Friends {

    /** For {@code /friend}. */
    public static final String PERMISSION = "cyberente.friends";

    private static final Duration PERIOD = Duration.ofMillis(500);

    /** Without other servers only old requests are left to find. */
    private static final Duration PERIOD_ALONE = Duration.ofSeconds(5);

    private final Plugin plugin;
    private final Logger logger;
    private final Network network;
    private final TaskScheduler scheduler;
    private final PlayerSettings playerSettings;
    private final FriendBook book = new FriendBook();
    private final SharedState state;
    private final FriendActions actions;
    private final FriendDisplay display;
    private final FriendSettings settings;
    private final List<FriendListener> listeners = new CopyOnWriteArrayList<>();

    /** For the help of CyberEnte. */
    @Getter
    private final List<Command> commands;

    /**
     * Opens the database, blocks until connected or failed.
     *
     * @param sharedDatabase see {@link Databases#openShared}
     */
    public Friends(
            Plugin plugin,
            Databases databases,
            String sharedDatabase,
            Network network,
            TaskScheduler scheduler,
            Messages messages,
            MenuDialogs dialogs,
            PlayerSettings playerSettings,
            BedrockPlayers bedrockPlayers,
            PlayerNames names) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.network = network;
        this.scheduler = scheduler;
        this.playerSettings = playerSettings;
        PluginDatabase database = databases.openShared(sharedDatabase, plugin, FriendTables.ENTITIES);
        Transactions transactions = new Transactions(database.getHibernateConnection());
        FriendTables tables = new FriendTables();
        FriendChanges changes = new FriendChanges(tables, network.serverName());
        FriendLink link = new FriendLink(transactions, tables, changes, this.book, this::here, this::tell);
        this.state = new SharedState(this.logger, "Friends", database, transactions, link);
        this.actions = new FriendActions(this.state, changes);
        Whereabouts whereabouts = new Whereabouts(network);
        FriendView view = new FriendView(this.book, whereabouts, names);
        this.display = new FriendDisplay(
                this.book, view, Bukkit::getPlayer, network::isHidden, bedrockPlayers, scheduler, messages);
        FriendLookup lookup = new FriendLookup(this.book, whereabouts, databases.getPlayerDatabase());
        FriendControl control =
                new FriendControl(this, this.book, this.actions, lookup, view, network, scheduler, messages);
        FriendList list = new FriendList(this.book, view, control, bedrockPlayers, messages);
        FriendMenu menu = new FriendMenu(
                this.book, this.actions, control, list, view, whereabouts, playerSettings, dialogs, messages);
        this.settings = new FriendSettings(this.book, control, messages);
        this.commands = List.of(new FriendCommand(this.book, control, list, menu, view, playerSettings, messages));
    }

    // region Lifecycle
    /** In {@code onEnable}: Paper only takes commands then. */
    public void start() {
        this.settings.addTo(this.playerSettings);
        Bukkit.getPluginManager()
                .registerEvents(
                        new FriendPresence(this.actions, this.display, this.network::isHidden, this.scheduler),
                        this.plugin);
        this.plugin
                .getLifecycleManager()
                .registerEventHandler(
                        LifecycleEvents.COMMANDS,
                        event -> BrigadierCommands.register(event.registrar(), this.commands));
        this.state.start(this.scheduler, this.network.isEnabled() ? PERIOD : PERIOD_ALONE);
    }

    public void stop() {
        this.state.stop();
    }

    /** Everybody on this server and whether others may see him. */
    private Map<Person, Boolean> here() {
        Map<Person, Boolean> here = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) here.put(Person.of(player), !this.network.isHidden(player));
        return here;
    }
    // endregion

    // region For other plugins
    /** Whether the friends are current. If not (no database), the last known ones are still there. */
    public boolean isReady() {
        return this.state.isReady();
    }

    /** Both may be offline or on another server. */
    public boolean areFriends(UUID one, UUID other) {
        return this.book.areFriends(one, other);
    }

    /** All friends of a player by name, also those who are offline or on another server. */
    public List<Person> of(UUID player) {
        return this.book.friendsOf(player);
    }

    public void addListener(FriendListener listener) {
        this.listeners.add(listener);
    }

    /** Changes friendships. */
    public FriendActions actions() {
        return this.actions;
    }
    // endregion

    /** On a database thread, one after the other. */
    private void tell(List<FriendEvent> events, List<RelationChange> changes) {
        this.display.show(events);
        List<RelationChange> friendships = changes.stream()
                .filter(change -> change.isNewFriendship() || change.isEndOfFriendship())
                .toList();
        if (friendships.isEmpty() || this.listeners.isEmpty()) return;
        this.scheduler.runGlobal(() -> friendships.forEach(change -> {
            for (FriendListener listener : this.listeners) tell(listener, change);
        }));
    }

    /** A broken listener does not keep the others from hearing it. */
    private void tell(FriendListener listener, RelationChange change) {
        Person one = this.book.person(change.pair().first());
        Person other = this.book.person(change.pair().second());
        try {
            if (change.isNewFriendship()) listener.added(one, other);
            else listener.removed(one, other);
        } catch (RuntimeException ex) {
            this.logger.log(Level.SEVERE, "A plugin failed to handle a change of friends", ex);
        }
    }
}
