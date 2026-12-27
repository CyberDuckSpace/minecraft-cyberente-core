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
package de.datenente.cyberente.invsee;

import de.datenente.cyberente.inventories.InventoryAccess;
import de.datenente.cyberente.inventories.ItemContainer;
import de.datenente.cyberente.inventories.TradeReceipt;
import de.datenente.cyberente.inventories.ViewedItems;
import de.datenente.cyberente.inventories.ViewedItems.Answer;
import de.datenente.cyberente.inventories.ViewedItems.Found;
import de.datenente.cyberente.inventories.ViewedItems.Missing;
import de.datenente.cyberente.invsee.Layout.Button;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * The window of one viewer. It only shows copies: every click is cancelled and turned into a {@link Trade} with the real
 * inventory, so viewer and player may be on different threads (Folia) and the player may be offline. Used on the
 * viewer's thread.
 */
final class InvseeWindow implements InventoryHolder {

    /** The player's items may change all the time. */
    private static final long REFRESH_TICKS = 20;
    /** Offline items change only through other editors. */
    private static final int OFFLINE_REFRESHES = 5;

    record Target(UUID uuid, String name) {}

    private final Player viewer;
    private final Target target;
    private final boolean mayModify;
    private final InventoryAccess access;
    private final TaskScheduler scheduler;
    private final Messages messages;
    private final Inventory inventory;

    private ItemContainer container;
    /** Null for the group the player carries. */
    private @Nullable String group;

    private @Nullable ViewedItems shown;
    private @Nullable TaskHandle timer;
    /** Number of the newest request, older answers are ignored. */
    private int request;

    private int refreshes;
    /** A change is on its way, clicks wait. */
    private boolean busy;

    /** Trades whose item is on the cursor. */
    private final List<TradeReceipt> onCursor = new ArrayList<>();

    InvseeWindow(
            Player viewer,
            Target target,
            ItemContainer container,
            boolean mayModify,
            InventoryAccess access,
            TaskScheduler scheduler,
            Messages messages) {
        this.viewer = viewer;
        this.target = target;
        this.container = container;
        this.mayModify = mayModify;
        this.access = access;
        this.scheduler = scheduler;
        this.messages = messages;
        this.inventory =
                Bukkit.createInventory(this, Layout.WINDOW_SIZE, messages.text("invsee.window-title", target.name()));
    }

    @Override
    public @NotNull Inventory getInventory() {
        return this.inventory;
    }

    /** Loads the items first, so nobody sees an empty window. */
    void open() {
        this.access.read(this.viewer, this.target.uuid(), this.container, null).thenAccept(answer -> {
            if (!this.viewer.isConnected()) return;
            if (!this.show(answer)) return;
            // Null if another plugin or locked items forbid it
            if (this.viewer.openInventory(this.inventory) == null) return;
            this.timer =
                    this.scheduler.runOnTimer(this.viewer, handle -> this.tick(), null, REFRESH_TICKS, REFRESH_TICKS);
        });
    }

    void closed() {
        if (this.timer != null) this.timer.cancel();
        // The server moves the cursor item into the inventory after the event, on a quit before it saves the player
        this.scheduler.runOn(this.viewer, this::settleCursor, this::closeReceipts);
    }

    // region Showing
    private void tick() {
        this.refreshes++;
        this.settleCursor();
        boolean online = Bukkit.getPlayer(this.target.uuid()) != null;
        boolean changed = this.shown != null && this.shown.online() != online;
        if (!this.busy && (online || changed || this.refreshes % OFFLINE_REFRESHES == 0)) this.refresh();
    }

    private void refresh() {
        int number = ++this.request;
        this.access
                .read(this.viewer, this.target.uuid(), this.container, this.group)
                .thenAccept(answer -> {
                    if (number == this.request && this.viewer.isConnected()) this.show(answer);
                });
    }

    /** @return false if there is nothing to show */
    private boolean show(Answer answer) {
        switch (answer) {
            case Missing missing -> {
                // An open window keeps the last items, a moment later they may be there again
                if (this.shown == null) this.messages.send(this.viewer, problem(missing), this.target.name());
                return false;
            }
            case Found found -> this.render(found.items());
        }
        return true;
    }

    private static String problem(Missing missing) {
        return switch (missing) {
            case NO_COPY -> "invsee.no-copy";
            case UNAVAILABLE -> "invsee.unavailable";
            case UNREADABLE -> "invsee.unreadable";
        };
    }

    private void render(ViewedItems items) {
        this.shown = items;
        Layout layout = Layout.of(items.container());
        for (int place = 0; place < Layout.WINDOW_SIZE; place++) {
            Integer slot = layout.slotAt(place);
            Button button = Button.at(place);
            ItemStack item;
            if (slot != null) {
                ItemStack real = items.contents()[slot];
                item = real != null ? real.clone() : this.emptySlot(items.container(), slot);
            } else if (button != null) {
                item = this.button(button, items);
            } else {
                item = icon(Material.GRAY_STAINED_GLASS_PANE, Component.empty(), List.of());
            }
            this.inventory.setItem(place, item);
        }
    }

    private @Nullable ItemStack emptySlot(ItemContainer shownContainer, int slot) {
        String name = shownContainer == ItemContainer.INVENTORY ? Layout.NAMED_SLOTS.get(slot) : null;
        return name == null ? null : icon(Material.LIGHT_BLUE_STAINED_GLASS_PANE, this.messages.text(name), List.of());
    }

    private ItemStack button(Button button, ViewedItems items) {
        return switch (button) {
            case INVENTORY -> icon(Material.CHEST, this.messages.text("invsee.button.inventory"), List.of());
            case ENDER_CHEST -> icon(Material.ENDER_CHEST, this.messages.text("invsee.button.ender"), List.of());
            case GROUP ->
                icon(
                        Material.COMPASS,
                        this.messages.text("invsee.button.group", items.group()),
                        this.messages.lines(
                                "invsee.button.group-lore",
                                items.groups().indexOf(items.group()) + 1,
                                items.groups().size()));
            case INFO ->
                icon(
                        Material.NAME_TAG,
                        this.messages.text(
                                items.online() ? "invsee.info.online" : "invsee.info.offline", this.target.name()),
                        this.info(items));
            case LOG -> icon(Material.WRITABLE_BOOK, this.messages.text("invsee.button.log"), List.of());
            case CLOSE -> icon(Material.BARRIER, this.messages.text("invsee.button.close"), List.of());
        };
    }

    private List<Component> info(ViewedItems items) {
        if (!this.mayModify) return this.messages.lines("invsee.info.view");
        return this.messages.lines(items.online() ? "invsee.info.modify" : "invsee.info.modify-offline");
    }

    private static ItemStack icon(Material material, Component name, List<Component> lore) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> {
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(lore.stream()
                    .map(line -> line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE))
                    .toList());
        });
        return item;
    }
    // endregion

    // region Clicks
    void click(InventoryClickEvent event) {
        boolean own = event.getClickedInventory() instanceof PlayerInventory;
        InventoryAction action = event.getAction();
        boolean reachesWindow =
                action == InventoryAction.MOVE_TO_OTHER_INVENTORY || action == InventoryAction.COLLECT_TO_CURSOR;
        // Sorting the own items is fine as long as nothing moves between both inventories
        if (own && !reachesWindow && !this.busy) return;
        event.setCancelled(true);
        if (this.busy || event.getClickedInventory() == null) return;

        int slot = event.getSlot();
        if (own) {
            if (action == InventoryAction.MOVE_TO_OTHER_INVENTORY) this.later(() -> this.shiftIn(slot));
            return;
        }
        Button button = Button.at(slot);
        Integer target = Layout.of(this.container).slotAt(slot);
        ClickType type = event.getClick();
        if (button != null) {
            this.later(() -> this.press(button, type));
        } else if (target != null) {
            this.later(() -> this.trade(target, type));
        }
    }

    /** After the event: inventories must not be opened, closed or changed in it. */
    private void later(Runnable task) {
        this.busy = true;
        Runnable then = () -> {
            this.busy = false;
            if (this.isOpen()) task.run();
        };
        this.scheduler.runOn(this.viewer, then, null);
    }

    private boolean isOpen() {
        return this.viewer.getOpenInventory().getTopInventory().getHolder(false) == this;
    }

    private void press(Button button, ClickType type) {
        switch (button) {
            case INVENTORY -> this.switchTo(ItemContainer.INVENTORY, null);
            case ENDER_CHEST -> this.switchTo(ItemContainer.ENDER_CHEST, null);
            case GROUP -> {
                if (this.shown == null) return;
                List<String> groups = this.shown.groups();
                int step = type.isRightClick() ? -1 : 1;
                int next = Math.floorMod(groups.indexOf(this.shown.group()) + step, groups.size());
                this.switchTo(ItemContainer.INVENTORY, groups.get(next));
            }
            case INFO -> this.refresh();
            case LOG -> {
                this.viewer.closeInventory();
                this.viewer.performCommand("invsee " + this.target.name() + " " + InvseeCommand.LOG);
            }
            case CLOSE -> this.viewer.closeInventory();
        }
    }

    private void switchTo(ItemContainer newContainer, @Nullable String newGroup) {
        this.busy = true;
        int number = ++this.request;
        this.access
                .read(this.viewer, this.target.uuid(), newContainer, newGroup)
                .thenAccept(answer -> {
                    this.busy = false;
                    if (number != this.request || !this.viewer.isConnected()) return;
                    if (answer instanceof Missing missing) {
                        this.messages.send(this.viewer, problem(missing), this.target.name());
                        return;
                    }
                    this.container = newContainer;
                    this.group = newGroup;
                    this.show(answer);
                });
    }

    private void trade(int slot, ClickType type) {
        ViewedItems items = this.shown;
        if (items == null || !this.mayModify) return;
        ItemStack cursor = orNull(this.viewer.getItemOnCursor());
        Trade trade = Trade.click(type, items.contents()[slot], cursor);
        if (trade == null) return;
        TradeReceipt receipt = this.openTrade(trade);
        if (receipt == null) return;
        ItemStack paid = trade.paid();
        if (paid != null && cursor != null) this.viewer.setItemOnCursor(without(cursor, paid.getAmount()));
        this.send(items, slot, trade, receipt, !type.isShiftClick());
    }

    /** Shift click in the own inventory: into the shown one. */
    private void shiftIn(int ownSlot) {
        ViewedItems items = this.shown;
        ItemStack item = orNull(this.viewer.getInventory().getItem(ownSlot));
        if (items == null || item == null || !this.mayModify) return;
        int slot = Trade.slotFor(items.contents(), items.container().storage(), item);
        if (slot < 0) return;
        Trade trade = Trade.put(items.contents()[slot], item, item.getAmount());
        if (trade == null || trade.paid() == null) return;
        TradeReceipt receipt = this.openTrade(trade);
        if (receipt == null) return;
        this.viewer.getInventory().setItem(ownSlot, without(item, trade.paid().getAmount()));
        this.send(items, slot, trade, receipt, false);
    }

    /** Before the viewer pays. */
    private @Nullable TradeReceipt openTrade(Trade trade) {
        TradeReceipt receipt =
                this.access.openTrade(this.viewer, trade.paid(), trade.gained()).orElse(null);
        if (receipt == null) this.messages.send(this.viewer, "invsee.unavailable", this.target.name());
        return receipt;
    }

    /** The viewer has paid already. */
    private void send(ViewedItems items, int slot, Trade trade, TradeReceipt receipt, boolean toCursor) {
        this.busy = true;
        // An answer that is on its way still shows the old items
        this.request++;
        this.access
                .replace(this.viewer, this.target.uuid(), items, slot, trade.after())
                .thenAccept(done -> {
                    this.busy = false;
                    ItemStack back = done ? trade.gained() : trade.paid();
                    if (back == null) {
                        receipt.close();
                    } else {
                        this.give(receipt, back, toCursor);
                    }
                    if (!this.viewer.isConnected()) return;
                    if (!done) this.messages.send(this.viewer, "invsee.changed-meanwhile", this.target.name());
                    this.refresh();
                });
    }

    private void give(TradeReceipt receipt, ItemStack item, boolean toCursor) {
        if (!this.viewer.isConnected() || this.viewer.isDead()) {
            receipt.giveLater(item);
            return;
        }
        if (toCursor && this.isOpen() && orNull(this.viewer.getItemOnCursor()) == null) {
            receipt.onCursor(item);
            this.viewer.setItemOnCursor(item);
            this.onCursor.add(receipt);
            return;
        }
        receipt.give(this.viewer, item);
    }

    /** Once the cursor is empty, its items are in an inventory, which is saved then. */
    private void settleCursor() {
        if (this.onCursor.isEmpty() || orNull(this.viewer.getItemOnCursor()) != null) return;
        this.viewer.saveData();
        this.closeReceipts();
    }

    /** Also on a server stop: the players are saved after it. */
    void closeReceipts() {
        this.onCursor.forEach(TradeReceipt::close);
        this.onCursor.clear();
    }

    private static @Nullable ItemStack without(ItemStack item, int amount) {
        return item.getAmount() <= amount ? null : item.asQuantity(item.getAmount() - amount);
    }

    private static @Nullable ItemStack orNull(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item;
    }
    // endregion
}
