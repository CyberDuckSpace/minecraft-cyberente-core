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

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.preferences.Setting;
import de.datenente.cyberente.preferences.SettingStore;
import de.datenente.cyberente.settings.PlayerSettings.Option;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The page of a {@link Setting}: "not set" with what counts then, and its values. On the player's thread. */
final class ChoicePage<T> {

    private final SettingStore store;
    private final Menus menus;
    private final Messages messages;
    private final Component label;
    private final Setting<T> setting;
    private final List<Option<T>> options;

    ChoicePage(
            SettingStore store,
            Menus menus,
            Messages messages,
            Component label,
            Setting<T> setting,
            List<Option<T>> options) {
        this.store = store;
        this.menus = menus;
        this.messages = messages;
        this.label = label;
        this.setting = setting;
        this.options = List.copyOf(options);
    }

    /** What is chosen now. */
    Component value(Player player) {
        return this.setting.chosen(player).flatMap(this::name).orElseGet(() -> this.messages.text("settings.unset"));
    }

    private Optional<Component> name(T value) {
        return this.options.stream()
                .filter(option -> option.value().equals(value))
                .map(Option::name)
                .findFirst();
    }

    /** @param back shows the settings, also after a choice */
    void show(Player player, Runnable back) {
        Optional<T> chosen = this.setting.chosen(player);
        Component usual = name(this.setting.standard()).orElse(Component.empty());
        Menu.Builder menu = Menu.list(this.label).oneColumn().back(clicker -> back.run());
        menu.button(MenuEntry.of(this.messages.text("settings.standard", usual), Material.PAPER, clicker -> {
                    this.store.reset(clicker, this.setting);
                    back.run();
                })
                .withChosen(chosen.isEmpty()));
        for (Option<T> option : this.options) {
            menu.button(MenuEntry.of(option.name(), option.icon(), clicker -> {
                        this.store.choose(clicker, this.setting, option.value());
                        back.run();
                    })
                    .withChosen(chosen.filter(option.value()::equals).isPresent()));
        }
        this.menus.show(player, menu.build());
    }
}
