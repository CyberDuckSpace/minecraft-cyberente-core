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
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * {@code /update info <entry>}: what is known about it with a button to install its update and, with
 * {@link UpdaterModule#MANAGE_PERMISSION}, one for each switch. A click runs the command, which checks and answers.
 */
public final class EntryInfoMenu {

    private static final String COMMAND = "update ";
    private static final String ON = "on";
    private static final String OFF = "off";

    private final Menus menus;
    private final EntryInfoView view;
    private final Messages messages;

    public EntryInfoMenu(Menus menus, Messages messages) {
        this.menus = menus;
        this.view = new EntryInfoView(messages);
        this.messages = messages;
    }

    /**
     * On the thread of the sender; the console gets lines.
     *
     * @param back the menu before, null for none
     */
    void show(CommandSender sender, EntryInfo info, @Nullable Consumer<Player> back) {
        if (sender instanceof Player player) open(player, info, back);
        else this.view.lines(info).forEach(sender::sendMessage);
    }

    private void open(Player player, EntryInfo info, @Nullable Consumer<Player> back) {
        List<EntrySettings.Switch> switches = info.settings().switches();
        boolean manages = player.hasPermission(UpdaterModule.MANAGE_PERMISSION);
        List<EntrySettings.Switch> changeable =
                manages ? switches.stream().filter(EntryInfoMenu::hasCommand).toList() : List.of();
        List<Component> texts = new ArrayList<>(this.view.facts(info));
        texts.addAll(this.view.switches(
                switches.stream().filter(entry -> !changeable.contains(entry)).toList()));
        if (changeable.isEmpty() && !info.installable()) {
            Component text = Component.join(JoinConfiguration.newlines(), texts);
            this.menus.show(
                    player,
                    Menu.text(this.view.title(info), text, back == null ? this.menus.close() : this.menus.back(back)));
            return;
        }
        Menu.Builder menu = Menu.list(this.view.title(info)).oneColumn();
        texts.forEach(menu::text);
        if (info.installable()) menu.button(install(info));
        for (EntrySettings.Switch entry : changeable) menu.button(button(info, entry, back));
        if (back != null) menu.back(back);
        this.menus.show(player, menu.build());
    }

    /** The others are only in the file. */
    static boolean hasCommand(EntrySettings.Switch entry) {
        return entry.toggle() != EntrySettings.Toggle.NONE;
    }

    private MenuEntry install(EntryInfo info) {
        String command = COMMAND + "install " + info.settings().key();
        return MenuEntry.of(
                this.messages.text("updater.menu.install", info.available()),
                Material.EMERALD,
                clicker -> clicker.performCommand(command));
    }

    private MenuEntry button(EntryInfo info, EntrySettings.Switch entry, @Nullable Consumer<Player> back) {
        if (entry.on() == null) {
            String kinds = entry.kinds().isEmpty() ? PreReleases.NONE_WORD : String.join(", ", entry.kinds());
            return MenuEntry.of(
                    this.messages.text("updater.info.button", entry.name(), kinds),
                    Material.WRITABLE_BOOK,
                    clicker -> this.openKinds(clicker, info, entry, back));
        }
        String command = command(info.settings(), entry, entry.on() ? OFF : ON);
        return MenuEntry.of(
                this.messages.text(
                        "updater.info.button",
                        entry.name(),
                        this.messages.text(entry.on() ? "common.on" : "common.off")),
                entry.on() ? Material.LIME_DYE : Material.GRAY_DYE,
                clicker -> clicker.performCommand(command));
    }

    /** The kinds of pre-releases, each to be added or taken away. */
    private void openKinds(Player player, EntryInfo info, EntrySettings.Switch entry, @Nullable Consumer<Player> back) {
        Menu.Builder menu = Menu.list(this.messages.text("updater.info.button-kinds", entry.name()))
                .back(clicker -> this.open(clicker, info, back));
        for (PreReleases.Kind kind : PreReleases.Kind.values()) {
            String command = command(info.settings(), entry, flipped(entry.kinds(), kind.key()));
            menu.button(
                    MenuEntry.of(Component.text(kind.key()), Material.PAPER, clicker -> clicker.performCommand(command))
                            .withChosen(entry.kinds().contains(kind.key())));
        }
        this.menus.show(player, menu.build());
    }

    /** The kinds with this one, or without it if it is among them; as a word of the command. */
    static String flipped(List<String> kinds, String kind) {
        List<String> changed = new ArrayList<>(kinds);
        if (!changed.remove(kind)) changed.add(kind);
        return changed.isEmpty() ? PreReleases.NONE_WORD : String.join(",", changed);
    }

    /** For example {@code update notify viaversion off}. */
    static String command(EntrySettings settings, EntrySettings.Switch entry, String value) {
        return COMMAND + entry.toggle().word() + " " + settings.key() + " " + value;
    }
}
