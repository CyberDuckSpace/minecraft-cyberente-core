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
package de.datenente.cyberente.updater;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuPlace;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * {@code /update} and {@code /update list} for players: what the last check found (no new request), with a click to the
 * details of an entry. Installing and checking run the commands, which check the rights and answer.
 */
public final class UpdateMenu {

    private static final String COMMAND = "update";
    private static final String CHECK = COMMAND + " check";
    private static final String INSTALL_ALL = COMMAND + " install " + Updater.ALL;

    private final UpdaterModule module;
    private final EntryInfoMenu infoMenu;
    private final Menus menus;
    private final Messages messages;

    public enum Tab {
        /** What there is to do. */
        UPDATES("updater.menu.tab-updates", Material.EMERALD) {
            @Override
            List<UpdateStatus> of(List<UpdateStatus> all) {
                return all.stream().filter(UpdateStatus::isPending).toList();
            }
        },
        ALL("updater.menu.tab-all", Material.PAPER) {
            @Override
            List<UpdateStatus> of(List<UpdateStatus> all) {
                return all;
            }
        };

        private final String key;
        private final Material icon;

        Tab(String key, Material icon) {
            this.key = key;
            this.icon = icon;
        }

        abstract List<UpdateStatus> of(List<UpdateStatus> all);
    }

    public UpdateMenu(UpdaterModule module, Menus menus, Messages messages) {
        this.module = module;
        this.infoMenu = new EntryInfoMenu(menus, messages);
        this.menus = menus;
        this.messages = messages;
    }

    // region List
    /** On the player's thread. */
    public void open(Player player, Tab tab, MenuPlace place) {
        if (!this.isAllowed(player)) return;
        Updater updater = this.module.updater();
        if (!updater.enabled) {
            this.messages.send(player, "updater.is-off");
            return;
        }
        List<UpdateStatus> all = updater.runs.currentStatuses();
        List<UpdateStatus> shown = tab.of(all);
        Menu.Builder menu = Menu.list(this.messages.text("updater.menu.title"))
                .oneColumn()
                .searchable()
                .place(place);
        for (Tab other : Tab.values()) menu.tab(this.tab(other, all, other == tab));
        for (MessageLine note : notes(tab, all, updater.runs.targets.isEmpty())) menu.text(this.text(note));
        List<String> waiting = this.module.pendingRestart.names();
        if (!waiting.isEmpty()) menu.text(this.messages.text("updater.menu.restart", String.join(", ", waiting)));
        long installable =
                shown.stream().filter(status -> isInstallable(status)).count();
        if (tab == Tab.UPDATES && installable > 1) {
            menu.button(MenuEntry.of(
                    this.messages.text("updater.menu.install-all", installable),
                    Material.EMERALD_BLOCK,
                    clicker -> clicker.performCommand(INSTALL_ALL)));
        }
        for (UpdateStatus status : shown) menu.button(this.entry(status, back -> this.open(back, tab, place)));
        menu.button(MenuEntry.of(
                        this.messages.text("updater.menu.check"),
                        Material.SPYGLASS,
                        clicker -> clicker.performCommand(CHECK))
                .withHint(this.text(updater.plan())));
        this.menus.show(player, menu.build());
    }

    private MenuEntry tab(Tab tab, List<UpdateStatus> all, boolean chosen) {
        Component label = this.messages.text(tab.key, tab.of(all).size());
        return MenuEntry.of(label, tab.icon, clicker -> this.open(clicker, tab, new MenuPlace()))
                .withChosen(chosen);
    }

    private MenuEntry entry(UpdateStatus status, Consumer<Player> back) {
        String key = status.target().key();
        return MenuEntry.of(this.text(status.label()), icon(status), clicker -> {
                    if (this.isAllowed(clicker)) this.info(clicker, key, back);
                })
                .withHint(this.text(status.hint()));
    }

    /** Above the list: what is wrong (the tab with all entries says it at each), else why the list is empty. */
    static List<MessageLine> notes(Tab tab, List<UpdateStatus> all, boolean noTargets) {
        List<MessageLine> problems = tab == Tab.UPDATES ? UpdateReport.problems(all) : List.of();
        if (!problems.isEmpty() || !tab.of(all).isEmpty()) return problems;
        if (noTargets) return List.of(MessageLine.of("updater.status.no-targets"));
        return List.of(MessageLine.of(all.isEmpty() ? "updater.menu.not-checked" : "updater.menu.all-current"));
    }

    static Material icon(UpdateStatus status) {
        if (isInstallable(status)) return Material.EMERALD;
        if (status.isPending()) return Material.ORANGE_DYE;
        if (status.state() == UpdateStatus.State.READY) return Material.CLOCK;
        return status.isProblem() ? Material.ORANGE_DYE : Material.PAPER;
    }

    private static boolean isInstallable(UpdateStatus status) {
        return status.state() == UpdateStatus.State.INSTALLABLE;
    }

    /** The menu may be older than the rights of the player. */
    private boolean isAllowed(Player player) {
        if (player.hasPermission(Updater.PERMISSION)) return true;
        this.messages.send(player, "common.no-permission");
        return false;
    }

    private Component text(Object line) {
        return (Component) this.module.output.value(line, false);
    }
    // endregion

    /**
     * {@code /update info <entry>}: a menu, for the console lines.
     *
     * @param back the menu before, null for none
     */
    public void info(CommandSender sender, String entry, @Nullable Consumer<Player> back) {
        this.module.info(sender, entry, info -> {
            if (info.isPresent()) {
                this.infoMenu.show(sender, info.get(), back);
                return;
            }
            String known = String.join(", ", this.module.entryKeys());
            this.messages.send(sender, "updater.manage.unknown-entry", entry, known);
        });
    }
}
