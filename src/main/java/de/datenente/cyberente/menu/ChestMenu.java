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

import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** A menu as chest ({@link MenuStyle#CHEST}); nothing can be taken out or put in. */
final class ChestMenu implements InventoryHolder {

    /** An item to click; it closes the chest first. */
    record Button(Component label, Material icon, Consumer<Player> onClick) {}

    /** Item descriptions do not wrap by themselves. */
    static final int LINE_LENGTH = 45;

    private final TaskScheduler scheduler;
    private final Inventory inventory;
    private final Map<Integer, Button> buttons = new HashMap<>();

    ChestMenu(TaskScheduler scheduler, Component title, List<Component> info, List<Button> buttons, Button exit) {
        this.scheduler = scheduler;
        ChestLayout layout = ChestLayout.of(buttons.size());
        this.inventory = Bukkit.createInventory(this, layout.size(), title);
        ItemStack filler = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE);
        filler.setData(
                DataComponentTypes.TOOLTIP_DISPLAY,
                TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
        for (int slot = 0; slot < layout.size(); slot++) this.inventory.setItem(slot, filler);
        if (!info.isEmpty()) this.inventory.setItem(layout.info(), information(title, info));
        for (int i = 0; i < buttons.size(); i++) put(layout.buttons().get(i), buttons.get(i));
        put(layout.exit(), exit);
    }

    private void put(int slot, Button button) {
        this.buttons.put(slot, button);
        ItemStack item = ItemStack.of(button.icon());
        item.editMeta(meta -> meta.itemName(button.label()));
        this.inventory.setItem(slot, item);
    }

    private static ItemStack information(Component title, List<Component> info) {
        ItemStack item = ItemStack.of(Material.BOOK);
        item.editMeta(meta -> {
            meta.itemName(title);
            List<Component> lore = new ArrayList<>();
            for (Component text : info) lore.addAll(lines(text));
            meta.lore(lore);
        });
        return item;
    }

    /** Short texts keep their colors, long ones are wrapped without. */
    static List<Component> lines(Component text) {
        String plain = PlainTextComponentSerializer.plainText().serialize(text);
        if (plain.length() <= LINE_LENGTH && plain.indexOf('\n') < 0) {
            return List.of(text.colorIfAbsent(NamedTextColor.WHITE)
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return wrap(plain).stream()
                .<Component>map(
                        line -> Component.text(line, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))
                .toList();
    }

    static List<String> wrap(String text) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                if (!line.isEmpty() && line.length() + 1 + word.length() > LINE_LENGTH) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                if (!line.isEmpty()) line.append(' ');
                line.append(word);
            }
            lines.add(line.toString());
        }
        return lines;
    }

    /** On the player's thread. */
    void open(Player player) {
        player.openInventory(this.inventory);
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    /** A tick later, as inventories must not be changed during the click. */
    private void click(Player player, int slot) {
        Button button = this.buttons.get(slot);
        if (button == null) return;
        this.scheduler.runOn(
                player,
                () -> {
                    // A second click in the same tick
                    if (player.getOpenInventory().getTopInventory().getHolder(false) != this) return;
                    player.closeInventory();
                    button.onClick().accept(player);
                },
                null);
    }

    /** Registered once by Core, for the menus of all plugins. */
    static final class Clicks implements Listener {

        @EventHandler
        public void onClick(InventoryClickEvent event) {
            if (!(event.getView().getTopInventory().getHolder(false) instanceof ChestMenu menu)) return;
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) menu.click(player, event.getRawSlot());
        }

        @EventHandler
        public void onDrag(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder(false) instanceof ChestMenu) event.setCancelled(true);
        }
    }
}
