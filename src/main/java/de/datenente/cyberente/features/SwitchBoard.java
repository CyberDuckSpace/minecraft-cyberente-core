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
package de.datenente.cyberente.features;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuPlace;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * The one window for the switches of all plugins: a tab for each plugin, groups, search. It stays open while an admin
 * clicks. A plugin adds its switches while it is being enabled and gets the part of its command that belongs to them:
 *
 * <pre>{@code
 * Switches<Feature> features = new Switches<>(Feature.class, config);
 * SwitchCommands<Feature> part = core.getSwitchBoard().add(tab, PERMISSION, "/space", features, messages);
 * }</pre>
 */
public final class SwitchBoard {

    /** Shorter lists are shown at once, without a level for the groups. */
    private static final int GROUPS_FROM = 12;

    private final TaskScheduler scheduler;
    private final Menus menus;
    private final Messages messages;
    private final Logger logger;
    private final List<SwitchList<?>> lists = new CopyOnWriteArrayList<>();

    public SwitchBoard(TaskScheduler scheduler, Menus menus, Messages messages, Logger logger) {
        this.scheduler = scheduler;
        this.menus = menus;
        this.messages = messages;
        this.logger = logger;
    }

    /**
     * @param permission who may see and change them
     * @param command what comes before {@code enable} and {@code disable}, with the slash, for example {@code /space features}
     * @param texts of the plugin, with those of the core behind them
     */
    public <S extends Enum<S> & Switch<S>> SwitchCommands<S> add(
            PluginTab plugin, String permission, String command, Switches<S> switches, Messages texts) {
        SwitchList<S> list = new SwitchList<>(plugin, permission, command, switches, texts);
        this.lists.add(list);
        return new SwitchCommands<>(this, list, this.scheduler, this.messages);
    }

    /** A place in the window. */
    private record View<S extends Enum<S> & Switch<S>>(
            SwitchList<S> list, SwitchList.@Nullable Group<S> group, MenuPlace place) {}

    // region Window
    /** On the player's thread; the caller has checked the permission. */
    <S extends Enum<S> & Switch<S>> void open(Player player, SwitchList<S> list) {
        show(player, new View<>(list, null, new MenuPlace()), null);
    }

    private <S extends Enum<S> & Switch<S>> void show(Player player, View<S> view, @Nullable Component news) {
        // The window may be older than his rights
        if (!player.hasPermission(view.list().permission())) {
            this.menus.closeWindow(player);
            this.messages.send(player, "common.no-permission");
            return;
        }
        SwitchList<S> list = view.list();
        Menu.Builder menu = Menu.list(title(view)).staysOpen().place(view.place());
        menu.text(news == null ? this.messages.text("features.hint") : news);
        for (SwitchList<?> other : this.lists) {
            if (!player.hasPermission(other.permission())) continue;
            menu.tab(other.plugin().entry(other == list, clicker -> open(clicker, other)));
        }
        List<S> all = list.switches().all();
        if (view.group() != null) {
            menu.buttons(buttons(view, view.group().features())).searchable();
            menu.back(clicker -> open(clicker, list));
        } else if (all.size() < GROUPS_FROM || list.groups().size() < 2) {
            menu.buttons(buttons(view, all)).searchable();
        } else {
            for (SwitchList.Group<S> group : list.groups()) menu.button(groupButton(list, group));
            menu.searchable(buttons(view, all));
        }
        this.menus.show(player, menu.build());
    }

    private <S extends Enum<S> & Switch<S>> Component title(View<S> view) {
        Component plugin = view.list().plugin().name();
        return view.group() == null
                ? this.messages.text("features.heading", plugin)
                : this.messages.text("features.heading-group", plugin, nameOf(view.list(), view.group()));
    }

    private static Component nameOf(SwitchList<?> list, SwitchList.Group<?> group) {
        return list.texts().text(group.key().orElse("features.group.other"));
    }

    /** With all its switches in the hint, so on and off is seen without opening it. */
    private <S extends Enum<S> & Switch<S>> MenuEntry groupButton(SwitchList<S> list, SwitchList.Group<S> group) {
        long on = group.features().stream().filter(list.switches()::isOn).count();
        Component label = this.messages.text(
                "features.group", nameOf(list, group), on, group.features().size());
        List<Component> states = group.features().stream().map(list::label).toList();
        Material icon = on == 0 ? SwitchState.OFF.icon() : SwitchState.ON.icon();
        return MenuEntry.of(label, icon, clicker -> show(clicker, new View<>(list, group, new MenuPlace()), null))
                .withHint(Component.join(JoinConfiguration.newlines(), states));
    }

    private <S extends Enum<S> & Switch<S>> List<MenuEntry> buttons(View<S> view, List<S> features) {
        SwitchList<S> list = view.list();
        return features.stream()
                .map(feature -> MenuEntry.of(
                                list.label(feature),
                                list.switches().stateOf(feature).icon(),
                                clicker -> this.flip(clicker, view, feature))
                        .withHint(list.hint(feature)))
                .toList();
    }

    private <S extends Enum<S> & Switch<S>> void flip(Player player, View<S> view, S feature) {
        SwitchList<S> list = view.list();
        if (!player.hasPermission(list.permission())) {
            show(player, view, null);
            return;
        }
        this.scheduler.runGlobal(() -> {
            set(player, list, feature, !list.switches().isSwitchedOn(feature));
            Component news = list.news(feature);
            this.scheduler.runOn(player, () -> this.show(player, view, news), null);
        });
    }
    // endregion

    /**
     * On the global region.
     *
     * @return false if it already was like this
     */
    <S extends Enum<S> & Switch<S>> boolean set(CommandSender sender, SwitchList<S> list, S feature, boolean on) {
        if (!list.switches().set(feature, on)) return false;
        this.logger.info(sender.getName() + " switched " + feature.id() + (on ? " on" : " off") + " ("
                + list.plugin().id() + ")");
        if (feature.needsRestart()) return true;
        // Commands of a feature appear and disappear with it
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.scheduler.runOn(player, player::updateCommands, null);
        }
        return true;
    }

    /** The commands of the other plugins the sender may use. */
    List<String> others(CommandSender sender, SwitchList<?> own) {
        return this.lists.stream()
                .filter(list -> list != own && sender.hasPermission(list.permission()))
                .map(SwitchList::command)
                .toList();
    }
}
