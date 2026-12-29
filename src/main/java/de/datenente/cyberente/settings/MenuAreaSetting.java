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
import de.datenente.cyberente.menu.MenuAreas;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuIcon;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import java.util.Optional;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The setting for the style of each {@link MenuArea}, one level below the settings. On the player's thread. */
final class MenuAreaSetting {

    private final MenuAreas areas;
    private final Menus menus;
    private final Messages messages;

    MenuAreaSetting(MenuAreas areas, Menus menus, Messages messages) {
        this.areas = areas;
        this.menus = menus;
        this.messages = messages;
    }

    PlayerSetting entry() {
        return new PlayerSetting(
                this.messages.text("settings.areas.label"),
                Material.GLOW_ITEM_FRAME,
                this::summary,
                player -> !this.areas.all().isEmpty(),
                this::open);
    }

    private Component summary(Player player) {
        long own = this.areas.all().stream()
                .filter(area -> area.chosen(player).isPresent())
                .count();
        return own == 0 ? this.messages.text("settings.areas.none") : this.messages.text("settings.areas.own", own);
    }

    /** @param back shows the settings */
    private void open(Player player, Runnable back) {
        Menu.Builder menu = Menu.list(this.messages.text("settings.areas.label"))
                .oneColumn()
                .back(clicker -> back.run());
        for (MenuArea area : this.areas.all()) {
            Component label = this.messages.text("settings.entry", area.name(), value(player, area));
            menu.button(MenuEntry.of(label, area.icon(), clicker -> this.choose(clicker, area, back)));
        }
        this.menus.show(player, menu.build());
    }

    private void choose(Player player, MenuArea area, Runnable back) {
        Optional<AreaStyle> current = area.chosen(player);
        Component standard = this.messages.text("settings.areas.standard", name(MenuStyle.of(player)));
        Menu.Builder menu = Menu.list(area.name())
                .oneColumn()
                .back(clicker -> this.open(clicker, back))
                .button(option(standard, MenuIcon.of(Material.ITEM_FRAME), current.isEmpty(), clicker -> {
                    area.reset(clicker);
                    this.saved(clicker, area, back);
                }));
        for (AreaStyle style : area.styles(player)) {
            boolean chosen = current.filter(style::equals).isPresent();
            menu.button(option(name(style), icon(style), chosen, clicker -> {
                area.choose(clicker, style);
                this.saved(clicker, area, back);
            }));
        }
        this.menus.show(player, menu.build());
    }

    private MenuEntry option(Component name, MenuIcon icon, boolean chosen, Consumer<Player> onClick) {
        return MenuEntry.of(name, icon, onClick).withChosen(chosen);
    }

    private void saved(Player player, MenuArea area, Runnable back) {
        this.messages.send(player, "settings.areas.saved", area.name(), value(player, area));
        open(player, back);
    }

    private Component value(Player player, MenuArea area) {
        return area.chosen(player)
                .map(this::name)
                .orElseGet(() -> this.messages.text("settings.areas.standard", name(MenuStyle.of(player))));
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
