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

import de.datenente.cyberente.inventories.OpenEdit.Content;
import de.datenente.cyberente.inventories.OwedItems.Owed;
import de.datenente.cyberente.inventories.PendingEdits.OutcomeUnknownException;
import de.datenente.cyberente.inventories.ViewedItems.Answer;
import de.datenente.cyberente.inventories.ViewedItems.Found;
import de.datenente.cyberente.inventories.ViewedItems.Missing;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import de.datenente.cyberente.utils.hibernate.HibernateDatabase;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Reads and changes the items of any player for {@code /player}. Online players are changed in the game, offline ones
 * through the database: the change is stored and made on the next join.
 *
 * <p>All futures complete on the viewer's thread, or on another one if the viewer has left. They never fail.
 */
public final class InventoryAccess {

    /** What the database knows about an offline player. */
    private record Offline(Optional<InventoryCopy> copy, List<StoredEdit> pending, Snapshot groups) {}

    private final GroupInventories inventories;
    /** Groups with items of a player, without the ones wiped here. */
    private final Function<UUID, Snapshot> groups;
    /** Of another server (ADR-074): never live, never wiped here, applied by that server. */
    private final boolean remote;

    private final InventoryCopies copies;
    private final OwedItems owedItems;
    private final InventoryWipes wipes;
    private final EditStore store;
    /** Key of the inventories in {@link #store}. */
    private final String scope;

    private final PendingEdits pendingEdits;
    private final PlayerQueue queue;
    private final TaskScheduler scheduler;
    private final Logger logger;

    InventoryAccess(
            GroupInventories inventories,
            Function<UUID, Snapshot> groups,
            boolean remote,
            InventoryCopies copies,
            OwedItems owedItems,
            InventoryWipes wipes,
            EditStore store,
            String scope,
            PendingEdits pendingEdits,
            PlayerQueue queue,
            TaskScheduler scheduler,
            Logger logger) {
        this.inventories = inventories;
        this.groups = groups;
        this.remote = remote;
        this.copies = copies;
        this.owedItems = owedItems;
        this.wipes = wipes;
        this.store = store;
        this.scope = scope;
        this.pendingEdits = pendingEdits;
        this.queue = queue;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    // region Reading
    /** What to show; null for what the player has with him. */
    private record Wanted(
            ItemContainer container,
            @Nullable String group,
            @Nullable PlayMode mode) {

        private boolean isEnderChest() {
            return this.container == ItemContainer.ENDER_CHEST;
        }
    }

    /**
     * @param group null for the group the player carries; does not matter for the ender chest, which is always the one he has
     *     now, see {@link #readEnderChest}
     */
    public CompletableFuture<Answer> read(Player viewer, UUID target, ItemContainer container, @Nullable String group) {
        return read(viewer, target, new Wanted(container, container == ItemContainer.ENDER_CHEST ? null : group, null));
    }

    /** @param mode whose ender chest, null for the one the player has now */
    public CompletableFuture<Answer> readEnderChest(Player viewer, UUID target, @Nullable PlayMode mode) {
        return read(viewer, target, new Wanted(ItemContainer.ENDER_CHEST, null, mode));
    }

    private CompletableFuture<Answer> read(Player viewer, UUID target, Wanted wanted) {
        CompletableFuture<Answer> answer = new CompletableFuture<>();
        Player online = this.remote ? null : Bukkit.getPlayer(target);
        if (online != null) {
            this.runOn(
                    online,
                    () -> this.answer(viewer, answer, this.readOnline(online, wanted)),
                    () -> this.answer(viewer, answer, Missing.UNAVAILABLE));
            return answer;
        }
        this.queue
                .submit(target, () -> {
                    this.pendingEdits.settle(target);
                    return new Offline(this.store.copy(target), this.store.pending(target), this.groups.apply(target));
                })
                .whenComplete((offline, error) -> {
                    if (error != null) {
                        this.logFailure("read the items of " + target, error);
                        this.answer(viewer, answer, Missing.UNAVAILABLE);
                    } else {
                        // Decoding belongs on a server thread
                        this.runOn(
                                viewer,
                                () -> answer.complete(this.readOffline(offline, wanted)),
                                () -> answer.complete(Missing.UNAVAILABLE));
                    }
                });
        return answer;
    }

    private Answer readOnline(Player player, Wanted wanted) {
        PlayerSession session = this.inventories.session(player);
        String carried = session == null ? null : session.group();
        if (carried == null) return Missing.UNAVAILABLE;
        ItemContainer container = wanted.container();
        String group = Objects.requireNonNullElse(wanted.group(), carried);
        PlayMode mode = Objects.requireNonNullElse(wanted.mode(), session.enderChestMode());
        String place = wanted.isEnderChest() ? EnderChests.toEdit(mode) : group;
        try {
            Inventory live = InventoryCopies.live(player, session, container, place);
            @Nullable ItemStack[] contents =
                    live == null ? InventoryCopies.storedItems(session, container, place) : cloned(live.getContents());
            if (contents == null) return Missing.UNAVAILABLE;
            return new Found(new ViewedItems(
                    container,
                    group,
                    live != null,
                    sorted(session.slots().names(), carried),
                    wanted.isEnderChest() ? mode : null,
                    wanted.isEnderChest() ? modes(session.slots().names(), session.enderChestMode()) : List.of(),
                    contents,
                    null));
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not show the items of " + player.getName(), ex);
            return Missing.UNREADABLE;
        }
    }

    private Answer readOffline(Offline offline, Wanted wanted) {
        InventoryCopy copy = offline.copy().orElse(null);
        if (copy == null) return Missing.NO_COPY;
        ItemContainer container = wanted.container();
        String group = Objects.requireNonNullElse(wanted.group(), copy.group());
        PlayMode mode = Objects.requireNonNullElse(wanted.mode(), copy.mode());
        boolean carried = wanted.isEnderChest() ? mode.equals(copy.mode()) : group.equals(copy.group());
        String name = wanted.isEnderChest() ? EnderChests.name(mode) : group;
        try {
            @Nullable String text;
            boolean isOld = this.isWiped(copy.player(), copy.copiedAt());
            if (carried) {
                String copied = wanted.isEnderChest() ? copy.enderChest() : copy.contents();
                text = isOld ? null : copied;
            } else {
                switch (offline.groups().slots().get(name)) {
                    case Slot.Stored stored -> text = stored.items().contents();
                    case Slot.Empty empty -> text = null;
                    case Slot.Unreadable unreadable -> {
                        return Missing.UNREADABLE;
                    }
                    case null, default -> {
                        return Missing.UNAVAILABLE;
                    }
                }
            }
            @Nullable ItemStack[] contents =
                    text == null ? new ItemStack[container.size()] : ItemCodec.slots(text, container.size());
            for (StoredEdit stored : offline.pending()) {
                if (this.isWiped(copy.player(), stored.created())) continue;
                InventoryEdit edit = stored.edit();
                if (edit.container() != container || !isIn(edit, name, carried)) continue;
                new SlotChange(edit.slot(), ItemCodec.item(edit.before()), ItemCodec.item(edit.after()))
                        .apply(contents, container.storage());
            }
            long lastEdit = offline.pending().isEmpty()
                    ? 0
                    : offline.pending().getLast().id();
            return new Found(new ViewedItems(
                    container,
                    group,
                    carried,
                    sorted(offline.groups().slots().keySet(), copy.group()),
                    wanted.isEnderChest() ? mode : null,
                    wanted.isEnderChest() ? modes(offline.groups().slots().keySet(), copy.mode()) : List.of(),
                    contents,
                    new EditStore.Seen(copy.copiedAt(), lastEdit)));
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not show the items of " + copy.player(), ex);
            return Missing.UNREADABLE;
        }
    }

    /** Wipes are written down on the server that did them, so another one knows nothing of them. */
    private boolean isWiped(UUID player, long time) {
        return !this.remote && this.wipes.isOld(player, time);
    }

    private boolean isWiped(UUID player, LocalDateTime time) {
        return !this.remote && this.wipes.isOld(player, time);
    }

    /** @param name of the shown items, {@code carried} whether the player has them with him */
    private static boolean isIn(InventoryEdit edit, String name, boolean carried) {
        if (edit.container() == ItemContainer.ENDER_CHEST) {
            return EnderChests.ofEdit(edit.group()).equals(name);
        }
        return edit.group().equals(InventoryEdit.CARRIED)
                ? carried
                : edit.group().equals(name);
    }

    private static List<String> sorted(Set<String> names, String carried) {
        Set<String> all = new TreeSet<>(EnderChests.groups(names));
        all.add(carried);
        return List.copyOf(all);
    }

    private static List<PlayMode> modes(Set<String> names, PlayMode carried) {
        Set<PlayMode> all = new HashSet<>(EnderChests.modes(names));
        all.add(carried);
        return all.stream()
                .sorted(Comparator.comparing(PlayMode::isMain).reversed().thenComparing(PlayMode::id))
                .toList();
    }

    private static @Nullable ItemStack[] cloned(@Nullable ItemStack[] contents) {
        return Arrays.stream(contents)
                .map(item -> ItemCodec.isEmpty(item) ? null : item.clone())
                .toArray(ItemStack[]::new);
    }
    // endregion

    // region Changing
    /**
     * Replaces the item of one slot, but only if it still is what the editor saw. Right after {@link #openTrade}, if the
     * editor pays or gets something for it.
     *
     * @return whether it was replaced (offline: stored for the next join). Stays open if the server stops before that is
     *     known: the editor gets his items on a later join then
     */
    public CompletableFuture<Boolean> replace(
            Player editor, UUID target, ViewedItems seen, int slot, @Nullable ItemStack after) {
        CompletableFuture<Boolean> answer = new CompletableFuture<>();
        Owed owed = this.owedItems.claim(editor.getUniqueId());
        String group = seen.mode() == null ? seen.group() : EnderChests.toEdit(seen.mode());
        ItemStack before = seen.contents()[slot];
        InventoryEdit edit;
        try {
            edit = new InventoryEdit(
                    target,
                    editor.getName(),
                    seen.container(),
                    group,
                    slot,
                    ItemCodec.text(before),
                    ItemCodec.text(after));
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not change the items of " + target, ex);
            answer.complete(false);
            return answer;
        }

        Player online = this.remote ? null : Bukkit.getPlayer(target);
        if (seen.online() != (online != null)) {
            answer.complete(false);
        } else if (online != null) {
            SlotChange change = new SlotChange(slot, before, after);
            this.runOn(
                    online,
                    () -> this.answer(editor, answer, this.replaceOnline(online, edit, change)),
                    () -> this.answer(editor, answer, false));
        } else {
            // Without an outcome there is no answer
            this.replaceOffline(new Content(this.scope, edit, seen.seen()), owed)
                    .thenAccept(stored -> this.answer(editor, answer, stored));
        }
        return answer;
    }

    private boolean replaceOnline(Player target, InventoryEdit edit, SlotChange change) {
        PlayerSession session = this.inventories.session(target);
        // Items put into the inventory of a dead player would be lost on the respawn
        if (session == null || session.group() == null || target.isDead()) return false;
        try {
            Inventory live = InventoryCopies.live(target, session, edit.container(), edit.group());
            if (live != null) {
                if (!change.matches(live.getContents())) return false;
                live.setItem(change.slot(), change.after());
            } else {
                @Nullable ItemStack[] contents = InventoryCopies.storedItems(session, edit.container(), edit.group());
                if (contents == null || !change.matches(contents)) return false;
                contents[change.slot()] = change.after();
                this.copies.saveStored(target.getUniqueId(), session, edit, contents);
            }
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Could not change the items of " + target.getName(), ex);
            return false;
        }
        this.log(edit, change);
        this.copies.run(edit.player(), "log the changed items", () -> this.store.add(edit, EditState.APPLIED));
        return true;
    }

    /** @return fails if the outcome is not known */
    private CompletableFuture<Boolean> replaceOffline(Content content, @Nullable Owed owed) {
        InventoryEdit edit = content.edit();
        OpenEdit open;
        try {
            open = this.pendingEdits.open(content, owed);
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Could not write down a change of " + edit.player(), ex);
            return CompletableFuture.completedFuture(false);
        }
        return this.queue
                .submit(edit.player(), () -> this.pendingEdits.add(open))
                .handle((stored, error) -> {
                    if (error != null) {
                        this.failIfUnknown(HibernateDatabase.unwrap(error));
                        this.logFailure("change the items of " + edit.player(), error);
                        return false;
                    }
                    if (stored) {
                        this.logger.info(edit.editor() + " changed slot " + edit.slot() + " of " + edit.player() + " ("
                                + edit.container() + " " + edit.group() + "), follows on the next join");
                        if (!this.remote) this.applyIfOnline(edit.player());
                    }
                    return stored;
                });
    }

    /** The change waits on the disk: it is not sent any more because the server stops, or its answer is missing. */
    private void failIfUnknown(Throwable cause) {
        if (cause instanceof OutcomeUnknownException unknown) throw unknown;
        if (cause instanceof RejectedExecutionException stopping) throw stopping;
    }

    /** The player may have joined after the editor looked. */
    void applyIfOnline(UUID player) {
        Player online = Bukkit.getPlayer(player);
        if (online == null) return;
        this.scheduler.runOn(
                online,
                () -> {
                    PlayerSession session = this.inventories.session(online);
                    if (session != null) this.copies.applyPending(online, session);
                },
                null);
    }

    /**
     * Keeps the items of a change on the disk until the editor has them.
     *
     * @return empty if they cannot be written; the change must not happen then
     */
    public Optional<TradeReceipt> openTrade(Player editor, @Nullable ItemStack paid, @Nullable ItemStack gained) {
        try {
            return Optional.of(new TradeReceipt(
                    this.owedItems,
                    this.owedItems.open(editor.getUniqueId(), paid, gained),
                    this.inventories::handOut));
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Could not secure the items of a change by " + editor.getName(), ex);
            return Optional.empty();
        }
    }

    private void log(InventoryEdit edit, SlotChange change) {
        this.logger.info(edit.editor() + " changed slot " + edit.slot() + " of " + edit.player() + " ("
                + edit.container() + " " + edit.group() + "): " + describe(change.before()) + " -> "
                + describe(change.after()));
    }

    private static String describe(@Nullable ItemStack item) {
        return ItemCodec.isEmpty(item) ? "empty" : item.getAmount() + " " + item.getType();
    }
    // endregion

    /** The newest changes first; null if the database does not answer. */
    public CompletableFuture<@Nullable List<LogEntry>> log(Player viewer, UUID target, int first, int limit) {
        CompletableFuture<@Nullable List<LogEntry>> answer = new CompletableFuture<>();
        this.queue.submit(target, () -> this.store.log(target, first, limit)).whenComplete((edits, error) -> {
            if (error != null) {
                this.logFailure("read the log of " + target, error);
                this.answer(viewer, answer, null);
                return;
            }
            this.runOn(
                    viewer,
                    () -> answer.complete(edits.stream().map(this::toEntry).toList()),
                    () -> answer.complete(null));
        });
        return answer;
    }

    private LogEntry toEntry(StoredEdit stored) {
        InventoryEdit edit = stored.edit();
        ItemStack before = null;
        ItemStack after = null;
        try {
            before = ItemCodec.item(edit.before());
            after = ItemCodec.item(edit.after());
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Unreadable item in change " + stored.id(), ex);
        }
        PlayMode mode = edit.container() == ItemContainer.ENDER_CHEST
                ? EnderChests.mode(EnderChests.ofEdit(edit.group()))
                : null;
        return new LogEntry(
                stored.created(), edit.editor(), edit.container(), edit.group(), mode, stored.state(), before, after);
    }

    // region Threads
    private <T> void answer(Player viewer, CompletableFuture<T> future, T value) {
        this.runOn(viewer, () -> future.complete(value), () -> future.complete(value));
    }

    /** Runs exactly one of both. */
    private void runOn(Player player, Runnable task, Runnable left) {
        if (this.scheduler.runOn(player, task, left) == null) left.run();
    }
    // endregion

    private void logFailure(String action, Throwable error) {
        Throwable cause = HibernateDatabase.unwrap(error);
        // The connection check already reports it
        if (cause instanceof DatabaseUnavailableException) return;
        this.logger.log(Level.SEVERE, "Could not " + action, cause);
    }
}
