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
package de.datenente.cyberente.inventories;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.database.GroupInventoryDatabase;
import de.datenente.cyberente.hibernate.database.InventoryEditDatabase;
import de.datenente.cyberente.inventories.GroupSwitch.Outcome;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/**
 * Own inventory, level and XP per world group, own ender chest per mode. What a player has with them lives in their own data
 * file, all others in the database. Every method with a player runs on the player's thread.
 */
public final class GroupInventories {

    /** Group of all worlds without one. */
    public static final String DEFAULT_GROUP = "default";

    static final String FOLDER = "inventory";

    /**
     * Namespace of the marks in the player files, from when this was part of CyberEnte. Never change it or take the name
     * of the plugin: without the mark a player's items count as those of another group.
     */
    static final String NAMESPACE = "cyberente";

    /** Finds what the events miss: regrouped worlds, waiting switches, world changes on Folia (no event there). */
    private static final long CHECK_PERIOD_TICKS = 20;

    /** A crash loses the copy for {@code /player} of at most this time, never items. */
    private static final long COPY_PERIOD_TICKS = 5 * 60 * 20;

    /** Like the connection check of the database. */
    private static final long SETTLE_PERIOD_TICKS = 30 * 20;

    private final TaskScheduler scheduler;
    private final WorldsConfig worldsConfig;
    private final PlayModes modes;
    private final Messages messages;
    private final Logger logger;
    private final NamespacedKey groupKey;
    private final NamespacedKey keptGroupKey;
    private final NamespacedKey enderChestKey;

    private final PlayerQueue queue;
    private final InventoryRepository repository;
    private final GroupSwitch groupSwitch;
    private final PendingEdits pendingEdits;
    private final InventoryCopies copies;
    private final OwedItems owedItems;
    private final InventoryAccess access;
    private final GroupInventoryDatabase groupStore;
    private final InventoryEditDatabase editStore;
    private final InventoryWipes wipes;
    private final NamespacedKey wipedKey;

    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> lastWorldMissing = new ConcurrentHashMap<>();

    public GroupInventories(
            Logger logger,
            Path dataDirectory,
            Databases databases,
            TaskScheduler scheduler,
            WorldsConfig worldsConfig,
            PlayModes modes,
            Messages messages) {
        this.scheduler = scheduler;
        this.worldsConfig = worldsConfig;
        this.modes = modes;
        this.messages = messages;
        this.logger = logger;
        this.groupKey = new NamespacedKey(NAMESPACE, "inventory_group");
        this.keptGroupKey = new NamespacedKey(NAMESPACE, "kept_inventory_group");
        this.enderChestKey = new NamespacedKey(NAMESPACE, "ender_chest_mode");

        Path folder = dataDirectory.resolve(FOLDER);
        InventoryJournal journal = new InventoryJournal(folder, this.logger);
        this.queue = new PlayerQueue(databases.getExecutor());
        this.repository = new InventoryRepository(
                databases.getGroupInventoryDatabase(),
                journal,
                new LegacyInventories(folder),
                new DatabaseMarker(folder),
                this.logger);
        this.groupSwitch = new GroupSwitch(
                journal,
                System::currentTimeMillis,
                write -> this.queue.submit(write.player(), () -> {
                    this.repository.save(write);
                    return null;
                }),
                this.logger);
        this.wipes = new InventoryWipes(folder, System::currentTimeMillis, logger);
        this.wipedKey = new NamespacedKey(NAMESPACE, "inventory_wiped");
        this.owedItems = new OwedItems(folder, this.logger);
        this.editStore = databases.getInventoryEditDatabase();
        this.pendingEdits = new PendingEdits(
                new OpenEdits(folder, this.owedItems, this.logger),
                this.owedItems,
                this::editStore,
                this.editStore,
                this::handOut,
                PendingEdits.PAUSE,
                this.logger);
        this.copies = new InventoryCopies(
                this.editStore,
                this.pendingEdits,
                this.queue,
                this.groupSwitch,
                scheduler,
                new NamespacedKey(NAMESPACE, "applied_inventory_edits"),
                this.wipes,
                this.logger);
        this.groupStore = databases.getGroupInventoryDatabase();
        this.access = new InventoryAccess(
                this,
                player -> this.wipes.hideOld(player, this.repository.load(player)),
                false,
                this.copies,
                this.owedItems,
                this.wipes,
                this.editStore,
                this.groupStore.scope(),
                this.pendingEdits,
                this.queue,
                scheduler,
                this.logger);
    }

    /** For looking at and changing the items of any player. */
    public InventoryAccess access() {
        return this.access;
    }

    /**
     * For the items a player has under another key, those of another server (ADR-074): always as if he were offline.
     * Changes wait as pending edits of that key; the other server applies them on the join and every few minutes.
     *
     * @param scope key of the inventories, {@code KnownServer#scopes().key(DataKind.INVENTORIES)}
     */
    public InventoryAccess access(String scope) {
        if (scope.equals(this.groupStore.scope())) return this.access;
        GroupInventoryDatabase rows = this.groupStore.withScope(scope);
        return new InventoryAccess(
                this,
                player -> stored(rows.load(player)),
                true,
                this.copies,
                this.owedItems,
                this.wipes,
                editStore(scope),
                scope,
                this.pendingEdits,
                this.queue,
                this.scheduler,
                this.logger);
    }

    private static Snapshot stored(List<StoredInventory> rows) {
        Map<String, Slot> slots = new HashMap<>();
        for (StoredInventory row : rows) slots.put(row.group(), new Slot.Stored(row.items(), row.version()));
        return new Snapshot(slots, true, null);
    }

    private EditStore editStore(String scope) {
        return scope.equals(this.groupStore.scope()) ? this.editStore : this.editStore.withScope(scope);
    }

    public void start() {
        this.pendingEdits.restore();
        this.settleEdits();
        this.scheduler.runGlobalTimer(handle -> this.settleEdits(), SETTLE_PERIOD_TICKS, SETTLE_PERIOD_TICKS);
        this.scheduler.runGlobalTimer(
                handle -> {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        this.scheduler.runOn(player, () -> this.check(player, false), null);
                    }
                },
                CHECK_PERIOD_TICKS,
                CHECK_PERIOD_TICKS);
        this.scheduler.runGlobalTimer(
                handle -> {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        // While the database is down, the copies must not pile up
                        if (this.queue.isBusy(player.getUniqueId())) continue;
                        this.scheduler.runOn(player, () -> this.synchronize(player), null);
                    }
                },
                COPY_PERIOD_TICKS,
                COPY_PERIOD_TICKS);
    }

    /** Changes that a stop or a crash left open; again later while the database is away. */
    private void settleEdits() {
        for (UUID player : this.pendingEdits.waiting()) {
            if (this.queue.isBusy(player)) continue;
            this.queue
                    .submit(player, () -> {
                        this.pendingEdits.settle(player);
                        return null;
                    })
                    // The connection check reports a failure
                    .thenRun(() -> this.access.applyIfOnline(player));
        }
    }

    /** Items of an interrupted change, if the editor is here; else on the next join or respawn. From any thread. */
    void handOut(UUID editor) {
        Player online = Bukkit.getPlayer(editor);
        if (online == null) return;
        this.scheduler.runOn(
                online,
                () -> {
                    if (online.isConnected() && !online.isDead()) this.owedItems.handOut(online);
                },
                null);
    }

    /** Server stop: no quit events come any more. Not on Folia, the players belong to other threads there. */
    public void copyAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerSession session = this.session(player);
            if (session != null) this.copies.copy(player, session);
        }
    }

    @Nullable PlayerSession session(Player player) {
        return this.sessions.get(player.getUniqueId());
    }

    /** Copies the items for {@code /player} and makes the changes from there. */
    private void synchronize(Player player) {
        PlayerSession session = this.session(player);
        if (session == null) return;
        this.copies.copy(player, session);
        this.copies.applyPending(player, session);
    }

    /** Before the join: the world the player logged out in no longer exists. From any thread. */
    void setLastWorldMissing(UUID player, boolean missing) {
        if (missing) {
            this.lastWorldMissing.put(player, true);
        } else {
            this.lastWorldMissing.remove(player);
        }
    }

    void join(Player player) {
        this.sessions.put(player.getUniqueId(), this.newSession(player));
        this.check(player, true);
    }

    void quit(Player player) {
        PlayerSession session = this.sessions.remove(player.getUniqueId());
        if (session != null) this.copies.copy(player, session);
        this.modes.forget(player.getUniqueId());
    }

    /**
     * Switches the items if they do not belong to the world the player is in.
     *
     * @param now false: not again right after a failure
     */
    void check(Player player, boolean now) {
        // Before the respawn nobody knows yet which world comes next
        if (!player.isConnected() || player.isDead()) return;
        // Created here only after a plugin reload
        PlayerSession session = this.sessions.computeIfAbsent(player.getUniqueId(), uuid -> this.newSession(player));
        // Before a switch, which would store the old items as new ones
        wipe(player, session);
        if (now) this.owedItems.handOut(player);
        String before = session.group();
        Outcome outcome = session.check(this.groupOf(player), now);
        // With another ender chest the group may be the same: an admin put it into another mode
        if (outcome == Outcome.SWITCHED || !Objects.equals(before, session.group())) this.copies.copy(player, session);
        if (session.startLoading()) this.load(player, session);
        this.tell(player, session.news());
        // Last: whoever hears of a new mode finds the right items
        if (session.group() != null) this.modes.carries(player, session.group());
    }

    // region Emptying
    /**
     * Empties inventory, ender chest, level and XP in all world groups for good. Who is offline or dead follows as soon as
     * they are back. From any thread.
     *
     * @param target null for everybody
     * @param by who wants it, for the log
     * @throws IOException if it could not be saved; nothing is emptied then
     */
    public void empty(@Nullable UUID target, String by) throws IOException {
        this.wipes.add(target);
        this.logger.warning(by + " emptied the inventories of " + (target == null ? "all players" : target));
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (target != null && !target.equals(player.getUniqueId())) continue;
            this.scheduler.runOn(player, () -> this.check(player, true), null);
        }
    }

    private void wipe(Player player, PlayerSession session) {
        long last = this.wipes.last(player.getUniqueId());
        PersistentDataContainer data = player.getPersistentDataContainer();
        if (last <= data.getOrDefault(this.wipedKey, PersistentDataType.LONG, 0L)) return;
        session.slots().emptyUntil(last);
        this.owedItems.drop(player);
        // Returns the items on the cursor, in the crafting grid and in our windows to the inventory
        player.closeInventory();
        player.getInventory().clear();
        player.getEnderChest().clear();
        player.setLevel(0);
        player.setExp(0);
        player.setTotalExperience(0);
        data.set(this.wipedKey, PersistentDataType.LONG, last);
        player.saveData();
        this.copies.copy(player, session);
        this.logger.info("Emptied the inventories of " + player.getName());
        // New players had nothing
        if (player.hasPlayedBefore()) this.messages.send(player, "inventories.emptied");
    }
    // endregion

    /** Whether the player carries items of another group and must not use them; hints why now and then. */
    boolean isLocked(Player player) {
        PlayerSession session = this.sessions.get(player.getUniqueId());
        if (session == null) return false;
        if (session.isLocked()) {
            this.tell(player, session.hint());
            return true;
        }
        // Folia notices a change of the world up to a second later; until then he has the items of the other group
        return session.group() != null && !session.group().equals(this.groupOf(player));
    }

    private PlayerSession newSession(Player player) {
        UUID uuid = player.getUniqueId();
        return new PlayerSession(
                uuid,
                new PlayerCarrier(player, this.groupKey, this.keptGroupKey),
                new EnderChestCarrier(player, this.enderChestKey),
                group -> EnderChests.name(this.modes.ofGroup(group)),
                this.groupSwitch,
                System::currentTimeMillis,
                this.groupOf(player),
                this.lastWorldMissing.remove(uuid) != null);
    }

    private void load(Player player, PlayerSession session) {
        this.queue
                .submit(player.getUniqueId(), () -> this.repository.load(player.getUniqueId()))
                .exceptionally(error -> {
                    this.logger.log(Level.WARNING, "Could not load the inventories of " + player.getName(), error);
                    return Snapshot.nothing();
                })
                .thenAccept(snapshot -> this.scheduler.runOn(
                        player,
                        () -> {
                            // Here, not while loading: the player may have been emptied in between
                            session.loaded(this.wipes.hideOld(player.getUniqueId(), snapshot));
                            // The player may have rejoined with a new session
                            if (this.session(player) != session) return;
                            this.check(player, true);
                            this.synchronize(player);
                        },
                        null));
    }

    private void tell(Player player, @Nullable String key) {
        if (key != null) this.messages.send(player, key);
    }

    private String groupOf(Player player) {
        String group = this.worldsConfig.getWorldGroupKey(player.getWorld().getName());
        return group == null ? DEFAULT_GROUP : group;
    }
}
