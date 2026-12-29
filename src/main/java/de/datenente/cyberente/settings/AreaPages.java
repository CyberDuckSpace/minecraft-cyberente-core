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
package de.datenente.cyberente.settings;

import de.datenente.cyberente.menu.AreaStyle;
import de.datenente.cyberente.menu.ExtraStyle;
import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuArea;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuIcon;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * The pages behind the first one of {@code /settings}: the areas of each plugin, and what can be set for one of them.
 * On the player's thread.
 */
final class AreaPages {

    private final TaskScheduler scheduler;
    private final MenuAreas areas;
    private final Menus menus;
    private final Messages messages;

    AreaPages(TaskScheduler scheduler, MenuAreas areas, Menus menus, Messages messages) {
        this.scheduler = scheduler;
        this.areas = areas;
        this.menus = menus;
        this.messages = messages;
    }

    /** The button on the first page; empty while there is no area for the player. */
    Optional<MenuEntry> entry(Player player, Consumer<Player> back) {
        List<PluginTab> plugins = this.areas.plugins(player);
        if (plugins.isEmpty()) return Optional.empty();
        long own = this.areas.shownTo(player).stream()
                .filter(entry -> entry.area().chosen(player).isPresent())
                .count();
        Component value =
                own == 0 ? this.messages.text("settings.unset") : this.messages.text("settings.areas.own", own);
        Component label = this.messages.text("settings.entry", this.messages.text("settings.areas.label"), value);
        return Optional.of(MenuEntry.of(
                label, Material.GLOW_ITEM_FRAME, clicker -> this.showAreas(clicker, plugins.getFirst(), back)));
    }

    private void showAreas(Player player, PluginTab plugin, Consumer<Player> back) {
        Menu.Builder menu = Menu.list(this.messages.text("settings.areas.label"))
                .oneColumn()
                .searchable()
                .back(back);
        List<PluginTab> plugins = this.areas.plugins(player);
        if (plugins.size() > 1) {
            for (PluginTab tab : plugins) {
                menu.tab(tab.entry(tab.is(plugin), clicker -> this.showAreas(clicker, tab, back)));
            }
        }
        for (MenuAreas.Entry entry : this.areas.of(plugin, player)) {
            MenuArea area = entry.area();
            Component label = this.messages.text("settings.entry", area.name(), value(player, area));
            menu.button(MenuEntry.of(
                    label,
                    area.icon(),
                    clicker -> this.showArea(clicker, entry, next -> this.showAreas(next, plugin, back))));
        }
        this.menus.show(player, menu.build());
    }

    private void showArea(Player player, MenuAreas.Entry entry, Consumer<Player> back) {
        MenuArea area = entry.area();
        Consumer<Player> again = clicker -> this.showArea(clicker, entry, back);
        Optional<AreaStyle> current = area.chosen(player);
        Menu.Builder menu = Menu.list(area.name()).oneColumn().back(back);
        menu.button(MenuEntry.of(standard(player), Material.ITEM_FRAME, clicker -> {
                    this.areas.reset(clicker, area);
                    again.accept(clicker);
                })
                .withChosen(current.isEmpty()));
        for (AreaStyle style : area.styles(player)) {
            menu.button(MenuEntry.of(name(style), icon(style), clicker -> {
                        this.areas.choose(clicker, area, style);
                        again.accept(clicker);
                    })
                    .withChosen(current.filter(style::equals).isPresent()));
        }
        // They may run it from any thread
        Consumer<Player> later = clicker -> this.scheduler.runOn(clicker, () -> again.accept(clicker), null);
        entry.settings().stream()
                .filter(setting -> setting.shown().test(player))
                .map(setting -> setting.button(this.messages, player, later))
                .forEach(menu::button);
        this.menus.show(player, menu.build());
    }

    private Component value(Player player, MenuArea area) {
        return area.chosen(player).map(this::name).orElseGet(() -> this.messages.text("settings.unset"));
    }

    private Component standard(Player player) {
        return this.messages.text("settings.standard", name(MenuStyle.standardOf(player)));
    }

    private Component name(AreaStyle style) {
        return switch (style) {
            case MenuStyle own -> this.messages.text(StyleLook.of(own).nameKey());
            case ExtraStyle extra -> extra.name();
        };
    }

    private static MenuIcon icon(AreaStyle style) {
        return switch (style) {
            case MenuStyle own -> MenuIcon.of(StyleLook.of(own).icon());
            case ExtraStyle extra -> extra.icon();
        };
    }
}
