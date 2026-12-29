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
import de.datenente.cyberente.menu.MenuAreas;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * What a player can choose for himself ({@code /settings}). The first entries are how he sees menus, other plugins add
 * theirs while they are being enabled:
 *
 * <pre>{@code
 * core.getPlayerSettings().add(new PlayerSetting(
 *         messages.text(SIDEBAR),
 *         Material.OAK_SIGN,
 *         player -> messages.text(sidebars.isHidden(player) ? "common.off" : "common.on"),
 *         player -> player.hasPermission(SidebarCommand.PERMISSION),
 *         (player, reopen) -> {
 *             sidebars.toggle(player);
 *             reopen.run();
 *         }));
 * }</pre>
 */
public final class PlayerSettings {

    /** Permission for {@code /settings} and for buttons that lead there. */
    public static final String PERMISSION = "cyberente.settings";

    private final TaskScheduler scheduler;
    private final Menus menus;
    private final Messages messages;
    private final MenuStyleSetting menuStyle;
    private final List<PlayerSetting> settings = new CopyOnWriteArrayList<>();

    public PlayerSettings(TaskScheduler scheduler, Menus menus, MenuAreas areas, Messages messages) {
        this.scheduler = scheduler;
        this.menus = menus;
        this.messages = messages;
        this.menuStyle = new MenuStyleSetting(menus, messages);
        add(this.menuStyle.entry());
        add(new MenuAreaSetting(areas, menus, messages).entry());
    }

    /** Adds an entry below the others. */
    public void add(PlayerSetting setting) {
        this.settings.add(setting);
    }

    /** Shows the settings. On the player's thread. */
    public void open(Player player) {
        open(player, null);
    }

    /**
     * Shows the settings as part of another menu. On the player's thread.
     *
     * @param back opens that menu; null for a button that only closes
     */
    public void open(Player player, @Nullable Consumer<Player> back) {
        List<MenuEntry> buttons = this.settings.stream()
                .filter(setting -> setting.shown().test(player))
                .map(setting -> button(player, setting, back))
                .toList();
        Menu.Builder menu =
                Menu.list(this.messages.text("settings.title")).buttons(buttons).oneColumn();
        if (back != null) menu.back(back);
        this.menus.show(player, menu.build());
    }

    private MenuEntry button(Player player, PlayerSetting setting, @Nullable Consumer<Player> back) {
        Component label = this.messages.text(
                "settings.entry", setting.label(), setting.value().apply(player));
        return MenuEntry.of(label, setting.icon(), clicker -> {
            // The menu may be older than his rights
            if (setting.shown().test(clicker)) setting.onClick().accept(clicker, reopen(clicker, back));
        });
    }

    private Runnable reopen(Player player, @Nullable Consumer<Player> back) {
        return () -> this.scheduler.runOn(player, () -> open(player, back), null);
    }

    /** Lets the player choose how he sees menus; then come the settings. On the player's thread. */
    void chooseMenuStyle(Player player) {
        this.menuStyle.choose(player, reopen(player, null));
    }

    /**
     * Saves how the player sees all menus without a choice of their own and tells him. On the player's thread.
     *
     * @return false if he cannot use that style, he is told so
     */
    public boolean setMenuStyle(Player player, MenuStyle style) {
        return this.menuStyle.save(player, style);
    }
}
