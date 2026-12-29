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
import de.datenente.cyberente.menu.MenuArea;
import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.preferences.SettingStore;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import org.bukkit.entity.Player;

/**
 * The areas of {@code /settings}. A plugin adds each of its areas once while it is being enabled and shows its menus with
 * the area:
 *
 * <pre>{@code
 * PluginTab space = new PluginTab("space", messages.text(NAME), MenuIcon.of(Material.ENDER_EYE));
 * MenuArea missions = core.getMenuAreas().add(space, new MenuArea("missions", messages.text(TITLE), icon));
 * Menus menus = core.getMenus().in(missions);
 * }</pre>
 */
public final class MenuAreas {

    /** An area with what else can be set there. */
    record Entry(PluginTab plugin, MenuArea area, Predicate<Player> shown, List<PlayerSetting> settings) {}

    private final List<Entry> entries = new CopyOnWriteArrayList<>();
    private final SettingStore store;

    public MenuAreas(SettingStore store) {
        this.store = store;
    }

    /** @return the same area, for {@link de.datenente.cyberente.menu.Menus#in} */
    public MenuArea add(PluginTab plugin, MenuArea area) {
        return add(plugin, area, player -> true);
    }

    /** @param shown who has menus there; the others do not see the area in their settings */
    public MenuArea add(PluginTab plugin, MenuArea area, Predicate<Player> shown) {
        if (find(area.id()).isPresent()) throw new IllegalArgumentException("There already is an area " + area.id());
        this.store.add(area.setting());
        this.entries.add(new Entry(plugin, area, shown, new CopyOnWriteArrayList<>()));
        return area;
    }

    /**
     * For an area several plugins have menus of, for example trade: the first one adds it, the others get the same.
     */
    public MenuArea share(PluginTab plugin, MenuArea area) {
        return find(area.id()).map(Entry::area).orElseGet(() -> add(plugin, area));
    }

    /** Something else to set in an area, below its style: for example the keys of a kind of vehicle. */
    public void addSetting(MenuArea area, PlayerSetting setting) {
        find(area.id())
                .orElseThrow(() -> new IllegalArgumentException("There is no area " + area.id()))
                .settings()
                .add(setting);
    }

    /** On the player's thread. */
    void choose(Player player, MenuArea area, AreaStyle style) {
        this.store.choose(player, area.setting(), style.id());
    }

    /** Back to the standard. On the player's thread. */
    void reset(Player player, MenuArea area) {
        this.store.reset(player, area.setting());
    }

    /** All of them, in the order they were added. */
    public List<MenuArea> all() {
        return this.entries.stream().map(Entry::area).toList();
    }

    Optional<Entry> find(String id) {
        return this.entries.stream()
                .filter(entry -> entry.area().id().equals(id))
                .findFirst();
    }

    /** The areas the player has menus in. */
    List<Entry> shownTo(Player player) {
        return this.entries.stream().filter(entry -> entry.shown().test(player)).toList();
    }

    /** The plugins with areas for the player. */
    List<PluginTab> plugins(Player player) {
        List<Entry> shown = shownTo(player);
        return shown.stream()
                .map(entry -> entry.plugin().id())
                .distinct()
                .map(id -> shown.stream()
                        .map(Entry::plugin)
                        .filter(plugin -> plugin.id().equals(id))
                        .findFirst()
                        .orElseThrow())
                .toList();
    }

    List<Entry> of(PluginTab plugin, Player player) {
        return shownTo(player).stream()
                .filter(entry -> entry.plugin().is(plugin))
                .toList();
    }
}
