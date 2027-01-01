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

import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import de.datenente.cyberente.utils.hibernate.HibernateDatabase;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.LongStream;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/**
 * Copies the items of online players into the database and makes the changes that were stored while they were offline.
 * Methods with a player run on the player's thread.
 */
final class InventoryCopies {

    private static final long[] NONE = {};

    private final EditStore store;
    private final PendingEdits pendingEdits;
    private final PlayerQueue queue;
    private final GroupSwitch groupSwitch;
    private final TaskScheduler scheduler;
    private final InventoryWipes wipes;
    private final Logger logger;
    /** Ids of made changes, saved together with the items: after a crash none is made twice. */
    private final NamespacedKey appliedKey;

    InventoryCopies(
            EditStore store,
            PendingEdits pendingEdits,
            PlayerQueue queue,
            GroupSwitch groupSwitch,
            TaskScheduler scheduler,
            NamespacedKey appliedKey,
            InventoryWipes wipes,
            Logger logger) {
        this.store = store;
        this.pendingEdits = pendingEdits;
        this.queue = queue;
        this.groupSwitch = groupSwitch;
        this.scheduler = scheduler;
        this.appliedKey = appliedKey;
        this.wipes = wipes;
        this.logger = logger;
    }

    void copy(Player player, PlayerSession session) {
        String group = session.group();
        if (group == null) return;
        InventoryCopy copy;
        try {
            copy = new InventoryCopy(
                    player.getUniqueId(),
                    group,
                    ItemCodec.encode(player.getInventory().getContents()),
                    ItemCodec.encode(player.getEnderChest().getContents()),
                    session.enderChestMode(),
                    System.currentTimeMillis());
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not copy the items of " + player.getName(), ex);
            return;
        }
        this.run(copy.player(), "copy the items", () -> {
            this.pendingEdits.settle(copy.player());
            this.store.saveCopy(copy);
        });
    }

    /** Runs a database job in the background; failures are logged. */
    void run(UUID player, String action, Runnable job) {
        this.queue
                .submit(player, () -> {
                    job.run();
                    return null;
                })
                .exceptionally(error -> {
                    this.logFailure(player, action, error);
                    return null;
                });
    }

    // region Changes made while offline
    void applyPending(Player player, PlayerSession session) {
        UUID uuid = player.getUniqueId();
        this.queue
                .submit(uuid, () -> {
                    this.pendingEdits.settle(uuid);
                    return this.store.pending(uuid);
                })
                .thenAccept(edits -> {
                    if (edits.isEmpty()) return;
                    this.scheduler.runOn(player, () -> this.apply(player, session, edits), null);
                })
                .exceptionally(error -> {
                    this.logFailure(uuid, "load the changed items", error);
                    return null;
                });
    }

    private void apply(Player player, PlayerSession session, List<StoredEdit> edits) {
        // Items put into the inventory of a dead player would be lost on the respawn
        if (!player.isConnected() || player.isDead()) return;
        List<Long> applied = new ArrayList<>();
        List<Long> skipped = new ArrayList<>();
        List<Long> before = this.appliedBefore(player);
        for (StoredEdit edit : edits) {
            if (before.contains(edit.id())) {
                applied.add(edit.id());
                continue;
            }
            if (this.wipes.isOld(player.getUniqueId(), edit.created())) {
                skipped.add(edit.id());
                continue;
            }
            switch (this.applyOne(player, session, edit)) {
                case APPLIED -> applied.add(edit.id());
                case SKIPPED -> skipped.add(edit.id());
                // Stays pending
                case NO_ROOM -> {}
            }
        }
        if (applied.isEmpty() && skipped.isEmpty()) return;

        PersistentDataContainer data = player.getPersistentDataContainer();
        long[] done = LongStream.concat(
                        applied.stream().mapToLong(Long::longValue),
                        skipped.stream().mapToLong(Long::longValue))
                .toArray();
        data.set(this.appliedKey, PersistentDataType.LONG_ARRAY, done);
        player.saveData();
        this.logger.info("Changed items of " + player.getName() + " from /player: " + applied.size() + " applied, "
                + skipped.size() + " skipped");
        this.run(player.getUniqueId(), "finish the changed items", () -> {
            this.store.finish(applied, EditState.APPLIED);
            this.store.finish(skipped, EditState.SKIPPED);
        });
        this.copy(player, session);
    }

    private List<Long> appliedBefore(Player player) {
        long[] ids =
                player.getPersistentDataContainer().getOrDefault(this.appliedKey, PersistentDataType.LONG_ARRAY, NONE);
        return LongStream.of(ids).boxed().toList();
    }

    private SlotChange.Result applyOne(Player player, PlayerSession session, StoredEdit stored) {
        InventoryEdit edit = stored.edit();
        try {
            SlotChange change =
                    new SlotChange(edit.slot(), ItemCodec.item(edit.before()), ItemCodec.item(edit.after()));
            Inventory live = live(player, session, edit.container(), edit.group());
            if (live != null) {
                @Nullable ItemStack[] contents = live.getContents();
                SlotChange.Result result =
                        change.apply(contents, edit.container().storage());
                if (result == SlotChange.Result.APPLIED) live.setContents(contents);
                return result;
            }
            @Nullable ItemStack[] contents = storedItems(session, edit.container(), edit.group());
            if (contents == null) return SlotChange.Result.NO_ROOM;
            SlotChange.Result result = change.apply(contents, edit.container().storage());
            if (result == SlotChange.Result.APPLIED) {
                this.saveStored(player.getUniqueId(), session, edit, contents);
            }
            return result;
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Could not make change " + stored.id() + " of " + player.getName(), ex);
            return SlotChange.Result.NO_ROOM;
        }
    }
    // endregion

    // region Items of an online player
    /**
     * The inventory in the game, null if the group is not the one the player carries, or the ender chest not his at the moment.
     *
     * @param group see {@link InventoryEdit#group}
     */
    static @Nullable Inventory live(Player player, PlayerSession session, ItemContainer container, String group) {
        if (container == ItemContainer.ENDER_CHEST) {
            boolean here = EnderChests.ofEdit(group).equals(EnderChests.name(session.enderChestMode()));
            return here ? player.getEnderChest() : null;
        }
        boolean carried = group.equals(InventoryEdit.CARRIED) || group.equals(session.group());
        return carried ? player.getInventory() : null;
    }

    private static String slotName(ItemContainer container, String group) {
        return container == ItemContainer.ENDER_CHEST ? EnderChests.ofEdit(group) : group;
    }

    /** Items the player does not have with him, see {@link #live}; null if they are not known. */
    static @Nullable ItemStack @Nullable [] storedItems(PlayerSession session, ItemContainer container, String group)
            throws IOException {
        int size = container.size();
        String name = slotName(container, group);
        return switch (session.slots().find(name)) {
            case Slot.Stored stored -> ItemCodec.slots(stored.items().contents(), size);
            case Slot.Empty empty -> new ItemStack[size];
            case Slot.Unknown unknown -> null;
            case Slot.Unreadable unreadable -> throw new IOException("Unreadable items of " + name);
        };
    }

    /** Keeps level and XP. */
    void saveStored(UUID player, PlayerSession session, InventoryEdit edit, @Nullable ItemStack[] contents)
            throws IOException {
        String name = slotName(edit.container(), edit.group());
        String text = ItemCodec.encode(contents);
        GroupItems items = session.slots().find(name) instanceof Slot.Stored stored
                ? new GroupItems(text, stored.items().level(), stored.items().exp())
                : new GroupItems(text, 0, 0f);
        this.groupSwitch.store(player, session.slots(), name, items);
    }
    // endregion

    private void logFailure(UUID player, String action, Throwable error) {
        Throwable cause = HibernateDatabase.unwrap(error);
        // The connection check already reports it
        if (cause instanceof DatabaseUnavailableException) return;
        if (cause instanceof RejectedExecutionException) {
            this.logger.warning("Could not " + action + " of " + player + ", the server stops");
            return;
        }
        this.logger.log(Level.SEVERE, "Could not " + action + " of " + player, cause);
    }
}
