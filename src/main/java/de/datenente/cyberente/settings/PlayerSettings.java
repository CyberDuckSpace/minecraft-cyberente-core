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
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.preferences.Setting;
import de.datenente.cyberente.preferences.SettingStore;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * What a player can choose for himself ({@code /settings}). The first page has what counts everywhere, the areas
 * ({@link MenuAreas}) are behind it. Other plugins add their settings while they are being enabled:
 *
 * <pre>{@code
 * PlayerSettings settings = core.getPlayerSettings();
 * core.getSettingStore().add(SIDEBAR, sidebars::update);
 * settings.add(settings.onOff(messages.text(TITLE), Material.OAK_SIGN, SIDEBAR)
 *         .onlyFor(player -> player.hasPermission(SidebarCommand.PERMISSION)));
 * }</pre>
 */
public final class PlayerSettings {

    /** Permission for {@code /settings} and for buttons that lead there. */
    public static final String PERMISSION = "cyberente.settings";

    private final TaskScheduler scheduler;
    private final SettingStore store;
    private final Menus menus;
    private final Messages messages;
    private final MenuStyleSetting menuStyle;
    private final AreaPages areaPages;
    private final List<PlayerSetting> settings = new CopyOnWriteArrayList<>();

    public PlayerSettings(
            TaskScheduler scheduler, SettingStore store, Menus menus, MenuAreas areas, Messages messages) {
        this.scheduler = scheduler;
        this.store = store;
        this.menus = menus;
        this.messages = messages;
        this.menuStyle = new MenuStyleSetting(store, menus, messages);
        store.add(MenuStyle.setting());
        add(this.menuStyle.entry());
        this.areaPages = new AreaPages(scheduler, areas, menus, messages);
    }

    /** Adds an entry to the first page. What only counts in an area belongs there: {@link MenuAreas#addSetting}. */
    public void add(PlayerSetting setting) {
        this.settings.add(setting);
    }

    // region Entries
    /**
     * One of the values of a choice.
     *
     * @param icon its item for players who see menus as chest
     */
    public record Option<T>(T value, Component name, Material icon) {}

    /**
     * An entry for a {@link Setting} with a few values, also for "not set". For {@link #add} or
     * {@link MenuAreas#addSetting}; the setting has to be in the {@link SettingStore}.
     */
    public <T> PlayerSetting choice(Component label, Material icon, Setting<T> setting, List<Option<T>> options) {
        ChoicePage<T> page = new ChoicePage<>(this.store, this.menus, this.messages, label, setting, options);
        return new PlayerSetting(label, icon, page::value, player -> true, page::show);
    }

    /** The same for on and off. */
    public PlayerSetting onOff(Component label, Material icon, Setting<Boolean> setting) {
        return choice(
                label,
                icon,
                setting,
                List.of(
                        new Option<>(true, this.messages.text("common.on"), Material.LIME_DYE),
                        new Option<>(false, this.messages.text("common.off"), Material.GRAY_DYE)));
    }
    // endregion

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
        Consumer<Player> again = clicker -> reopen(clicker, back).run();
        List<MenuEntry> buttons = this.settings.stream()
                .filter(setting -> setting.shown().test(player))
                .map(setting -> setting.button(this.messages, player, again))
                .toList();
        Menu.Builder menu =
                Menu.list(this.messages.text("settings.title")).buttons(buttons).oneColumn();
        this.areaPages.entry(player, clicker -> this.open(clicker, back)).ifPresent(menu::button);
        if (back != null) menu.back(back);
        this.menus.show(player, menu.build());
    }

    private Runnable reopen(Player player, @Nullable Consumer<Player> back) {
        return () -> this.scheduler.runOn(player, () -> open(player, back), null);
    }

    /** Lets the player choose how he sees menus; then come the settings. On the player's thread. */
    void chooseMenuStyle(Player player) {
        this.menuStyle.choose(player, reopen(player, null));
    }

    /**
     * Shows all menus without a choice of their own in the window of our mod and tells the player. On his thread.
     *
     * @return false if he does not have the mod, he is told so
     */
    boolean useMod(Player player) {
        return this.menuStyle.saveMod(player);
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
