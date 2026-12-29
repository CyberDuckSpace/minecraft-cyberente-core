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
package de.datenente.cyberente.menu;

import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

/**
 * Pictures in inventories that hold real items: the i that explains the inventory and what belongs into an empty slot.
 * One for all plugins, from Core:
 *
 * <pre>{@code
 * core.getSlotPictures().open(player, inventory, List.of(
 *         new SlotPicture.Info(8, messages.text(TITLE), List.of(messages.text(WHAT_FOR))),
 *         new SlotPicture.Wanted(13, messages.text(HELMET), List.of(MenuIcon.of(Material.IRON_HELMET)))));
 * }</pre>
 *
 * <ul>
 *   <li>For an inventory only this player has open, and on his thread.
 *   <li>Before a click puts something in, the pictures are gone, so your listeners only see real items. The same when the
 *       inventory closes. Listen with any priority but {@link EventPriority#LOWEST}.
 *   <li>At any other time ask {@link #isPicture} before you take an item out of the inventory.
 * </ul>
 */
public final class SlotPictures implements Listener {

    private static final NamespacedKey MARK = new NamespacedKey("cyberente", "slot_picture");

    /** Between two pictures in a slot. */
    private static final long CHANGE_TICKS = 30L;

    private final TaskScheduler scheduler;
    private final Map<UUID, Shown> shown = new ConcurrentHashMap<>();

    public SlotPictures(TaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    /** Opens the inventory with its pictures. */
    public void open(Player player, Inventory inventory, List<SlotPicture> pictures) {
        // Closes the inventory before, which removes that one from the map. Another plugin may not allow it
        if (player.openInventory(inventory) == null) return;
        Shown now = new Shown(inventory, List.copyOf(pictures));
        this.shown.put(player.getUniqueId(), now);
        now.draw();
        if (!now.changes()) return;
        this.scheduler.runOnTimer(player, handle -> next(player, now, handle), null, CHANGE_TICKS, CHANGE_TICKS);
    }

    private void next(Player player, Shown now, TaskHandle handle) {
        if (!isOpen(player, now)) {
            handle.cancel();
            return;
        }
        now.round++;
        now.draw();
    }

    private boolean isOpen(HumanEntity player, Shown now) {
        return this.shown.get(player.getUniqueId()) == now;
    }

    /** Whether it is one of the pictures and no real item. */
    public static boolean isPicture(@Nullable ItemStack item) {
        return item != null && item.getPersistentDataContainer().has(MARK);
    }

    // region Clicks
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        Shown now = this.shown.get(player.getUniqueId());
        if (now == null) return;
        if (isPicture(event.getCurrentItem()) && (now.isInfo(event.getRawSlot()) || !putsIn(event))) {
            event.setCancelled(true);
            return;
        }
        if (event.getRawSlot() >= now.inventory.getSize() && !event.isShiftClick()) return;
        now.clear();
        // After the click, whatever came of it
        this.scheduler.runOn(
                player,
                () -> {
                    if (isOpen(player, now)) now.draw();
                },
                null);
    }

    /** Whether a click on an empty slot could put something in. */
    private static boolean putsIn(InventoryClickEvent event) {
        ClickType click = event.getClick();
        return !event.getCursor().isEmpty() || click == ClickType.NUMBER_KEY || click == ClickType.SWAP_OFFHAND;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClose(InventoryCloseEvent event) {
        Shown now = this.shown.get(event.getPlayer().getUniqueId());
        if (now == null || !now.inventory.equals(event.getInventory())) return;
        this.shown.remove(event.getPlayer().getUniqueId());
        now.clearAll();
    }
    // endregion

    /** An open inventory; only on the thread of its player. */
    private static final class Shown {

        private final Inventory inventory;
        private final List<SlotPicture> pictures;
        private int round;

        private Shown(Inventory inventory, List<SlotPicture> pictures) {
            this.inventory = inventory;
            this.pictures = pictures;
        }

        private boolean changes() {
            return this.pictures.stream().anyMatch(SlotPicture.Wanted.class::isInstance);
        }

        private boolean isInfo(int slot) {
            return this.pictures.stream()
                    .anyMatch(picture -> picture instanceof SlotPicture.Info && picture.slot() == slot);
        }

        /** Into every slot without a real item. */
        private void draw() {
            for (SlotPicture picture : this.pictures) {
                ItemStack there = this.inventory.getItem(picture.slot());
                if (there == null || there.isEmpty() || isPicture(there)) {
                    this.inventory.setItem(picture.slot(), item(picture));
                }
            }
        }

        /** The i stays, nothing can be put there. */
        private void clear() {
            for (SlotPicture picture : this.pictures) {
                if (picture instanceof SlotPicture.Wanted) clear(picture.slot());
            }
        }

        private void clearAll() {
            for (SlotPicture picture : this.pictures) clear(picture.slot());
        }

        private void clear(int slot) {
            if (isPicture(this.inventory.getItem(slot))) this.inventory.setItem(slot, null);
        }

        private ItemStack item(SlotPicture picture) {
            ItemStack item = switch (picture) {
                case SlotPicture.Info info -> InfoItem.of(info.title(), info.texts());
                case SlotPicture.Wanted wanted -> wanted(wanted);
            };
            item.editPersistentDataContainer(data -> data.set(MARK, PersistentDataType.BOOLEAN, true));
            return item;
        }

        private ItemStack wanted(SlotPicture.Wanted wanted) {
            ItemStack item = wanted.icon(this.round).item();
            item.editMeta(meta -> meta.customName(wanted.text()
                    .colorIfAbsent(NamedTextColor.GRAY)
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)));
            return item;
        }
    }
}
