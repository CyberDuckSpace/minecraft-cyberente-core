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
import org.jetbrains.annotations.Nullable;

/** A menu as chest ({@link MenuStyle#CHEST}); nothing can be taken out or put in. A click closes it first, if it does not stay open. */
final class ChestMenu implements InventoryHolder {

    /** Item descriptions do not wrap by themselves. */
    static final int LINE_LENGTH = 45;

    private final TaskScheduler scheduler;
    private final Inventory inventory;
    private final Map<Integer, MenuEntry> buttons = new HashMap<>();

    private final boolean staysOpen;
    private final MenuEntry exit;

    /** A window that stays open could be clicked again before the next one is there. */
    private boolean clicked;

    ChestMenu(TaskScheduler scheduler, MenuPage page, MenuEntry exit) {
        this.scheduler = scheduler;
        this.staysOpen = page.staysOpen();
        this.exit = exit;
        ChestLayout layout = ChestLayout.of(page.buttons().size());
        this.inventory = Bukkit.createInventory(this, layout.size(), page.title());
        fill();
        if (!page.texts().isEmpty()) {
            this.inventory.setItem(ChestLayout.INFO, InfoItem.of(page.title(), page.texts()));
        }
        for (int i = 0; i < page.tabs().size(); i++) put(i, page.tabs().get(i));
        for (int i = 0; i < page.buttons().size(); i++) {
            put(layout.buttons().get(i), page.buttons().get(i));
        }
        put(layout.previous(), page.previous());
        put(layout.search(), page.search());
        put(layout.next(), page.next());
        put(layout.exit(), exit);
    }

    private void fill() {
        ItemStack filler = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE);
        filler.setData(
                DataComponentTypes.TOOLTIP_DISPLAY,
                TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
        for (int slot = 0; slot < this.inventory.getSize(); slot++) this.inventory.setItem(slot, filler);
    }

    private void put(int slot, @Nullable MenuEntry button) {
        if (button == null) return;
        this.buttons.put(slot, button);
        ItemStack item = button.icon().item();
        item.editMeta(meta -> {
            meta.itemName(button.label());
            if (button.hint() != null) meta.lore(lines(button.hint()));
            if (button.chosen()) meta.setEnchantmentGlintOverride(true);
        });
        this.inventory.setItem(slot, item);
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

    /** One that stays open would be behind a menu of another style. */
    static void close(Player player) {
        Inventory open = player.getOpenInventory().getTopInventory();
        if (open != null && open.getHolder(false) instanceof ChestMenu) player.closeInventory();
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    /** A tick later, as inventories must not be changed during the click. */
    private void click(Player player, int slot) {
        MenuEntry button = this.buttons.get(slot);
        if (button == null) return;
        this.scheduler.runOn(
                player,
                () -> {
                    // A second click in the same tick
                    if (player.getOpenInventory().getTopInventory().getHolder(false) != this) return;
                    if (this.clicked) return;
                    this.clicked = true;
                    if (!this.staysOpen || button == this.exit) player.closeInventory();
                    button.click(player, MenuAnswers.NONE);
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
