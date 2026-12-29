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
package de.datenente.cyberente.party;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.Whereabouts;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** {@code /party} without anything else: invitations, members and settings to click on. */
final class PartyMenu {

    /** More do not fit into a chest; the others can be invited with the command. */
    private static final int MAX_PLAYERS = 36;

    private final PartyBook book;
    private final PartyActions actions;
    private final PartyControl control;
    private final Whereabouts whereabouts;
    private final Network network;
    private final Menus menus;
    private final PlayerNames names;
    private final Messages messages;

    PartyMenu(
            PartyBook book,
            PartyActions actions,
            PartyControl control,
            Whereabouts whereabouts,
            Network network,
            Menus menus,
            PlayerNames names,
            Messages messages) {
        this.book = book;
        this.actions = actions;
        this.control = control;
        this.whereabouts = whereabouts;
        this.network = network;
        this.menus = menus;
        this.names = names;
        this.messages = messages;
    }

    // region Main menu
    void open(Player player) {
        if (!this.control.isReady(player)) return;
        UUID id = player.getUniqueId();
        Optional<Party> party = this.book.of(id);
        Menu.Builder menu = Menu.list(this.messages.text("party.menu.title"));
        List<MenuEntry> buttons = new ArrayList<>();
        for (PartyInvite invite : this.book.invitesFor(id)) {
            String inviter = invite.inviter().name();
            Component shown = this.names.of(invite.inviter().id(), inviter);
            buttons.add(button("party.menu.accept", Material.LIME_DYE, shown, clicker -> {
                this.control.accept(clicker, inviter, false, this::confirmJoin);
            }));
            buttons.add(button("party.menu.deny", Material.RED_DYE, shown, clicker -> {
                this.control.deny(clicker, inviter);
            }));
        }
        if (party.isEmpty()) {
            menu.text(this.messages.text("party.menu.none"));
            buttons.add(button("party.menu.invite", Material.PLAYER_HEAD, "", this::openInvite));
        } else {
            this.control.describe(party.get()).forEach(menu::text);
            addButtons(buttons, party.get(), id);
        }
        this.menus.show(player, menu.buttons(buttons).build());
    }

    private void addButtons(List<MenuEntry> buttons, Party party, UUID player) {
        boolean leads = party.leads(player);
        if (leads || party.has(PartySetting.INVITES)) {
            buttons.add(button("party.menu.invite", Material.PLAYER_HEAD, "", this::openInvite));
        }
        if (leads) {
            buttons.add(button("party.menu.members", Material.NAME_TAG, "", this::openMembers));
            buttons.add(button("party.menu.settings", Material.COMPARATOR, "", this::openSettings));
        }
        if (!party.isLeader(player)) {
            boolean follows = party.member(player).filter(PartyMember::follows).isPresent();
            String key = follows ? "party.menu.follow-on" : "party.menu.follow-off";
            buttons.add(button(key, Material.LEAD, "", clicker -> {
                this.control.afterwards(clicker, this.control.follow(clicker, !follows), () -> this.open(clicker));
            }));
            this.whereabouts
                    .serverOf(party.leader().id())
                    .filter(server -> !server.equals(this.network.serverName()))
                    .ifPresent(server ->
                            buttons.add(button("party.menu.to-leader", Material.ENDER_PEARL, server, clicker -> {
                                this.network.switchTo(clicker, server);
                            })));
        }
        buttons.add(button("party.menu.leave", Material.OAK_DOOR, "", this::confirmLeave));
    }
    // endregion

    // region Submenus
    private void openInvite(Player player) {
        Optional<Party> party = this.book.of(player.getUniqueId());
        List<MenuEntry> buttons = this.whereabouts.names().stream()
                .filter(name -> !name.equalsIgnoreCase(player.getName()))
                .filter(name -> party.flatMap(found -> found.member(name)).isEmpty())
                .limit(MAX_PLAYERS)
                .map(name -> button("party.menu.name", Material.PLAYER_HEAD, name, clicker -> {
                    this.control.invite(clicker, name);
                }))
                .toList();
        if (buttons.isEmpty()) this.messages.send(player, "party.menu.nobody");
        else submenu(player, "party.menu.invite", List.of(), buttons, this::open);
    }

    /** {@code /party list}: everybody with role and server. */
    void openMembers(Player player) {
        if (!this.control.isReady(player)) return;
        Optional<Party> party = this.book.of(player.getUniqueId());
        if (party.isEmpty()) {
            this.messages.send(player, PartyProblem.NO_PARTY.messageKey());
            return;
        }
        List<MenuEntry> buttons = PartyControl.leaderFirst(party.get()).stream()
                .map(member -> guarded(this.control.describe(member), Material.PLAYER_HEAD, clicker -> {
                    this.openMember(clicker, member.id());
                }))
                .toList();
        Component title = this.messages.text("party.list.header", buttons.size(), PartyRules.MAX_MEMBERS);
        this.menus.show(
                player,
                Menu.list(title).oneColumn().buttons(buttons).back(this::open).build());
    }

    /** What the player may do with a member; for all others the main menu. */
    private void openMember(Player player, UUID id) {
        UUID actor = player.getUniqueId();
        Optional<Party> found = this.book.of(actor);
        Optional<PartyMember> member = found.flatMap(party -> party.member(id));
        if (member.isEmpty()) {
            this.open(player);
            return;
        }
        Party party = found.get();
        String name = member.get().name();
        List<MenuEntry> buttons = new ArrayList<>();
        if (PartyRules.promote(party, actor, id).isEmpty()) {
            buttons.add(member("party.menu.promote", Material.GOLDEN_HELMET, name, this.actions::promote));
        }
        if (PartyRules.demote(party, actor, id).isEmpty()) {
            buttons.add(member("party.menu.demote", Material.LEATHER_HELMET, name, this.actions::demote));
        }
        if (PartyRules.transfer(party, actor, id).isEmpty()) {
            buttons.add(member("party.menu.transfer", Material.NETHER_STAR, name, this.actions::transfer));
        }
        if (PartyRules.kick(party, actor, id).isEmpty()) {
            buttons.add(member("party.menu.kick", Material.BARRIER, name, this.actions::kick));
        }
        if (buttons.isEmpty()) this.open(player);
        else
            submenu(
                    player,
                    "party.menu.members",
                    List.of(this.messages.text("party.menu.name", name(member.get()))),
                    buttons,
                    this::openMembers);
    }

    private MenuEntry member(String key, Material icon, String name, PartyControl.MemberAction action) {
        return button(key, icon, name, clicker -> {
            this.control.afterwards(clicker, this.control.withMember(clicker, name, action), () -> this.open(clicker));
        });
    }

    void openSettings(Player player) {
        Optional<Party> party = this.book.of(player.getUniqueId());
        Optional<PartyProblem> problem = party.isEmpty()
                ? Optional.of(PartyProblem.NO_PARTY)
                : PartyRules.changeSettings(party.get(), player.getUniqueId());
        if (problem.isPresent()) {
            this.messages.send(player, problem.get().messageKey());
            return;
        }
        List<MenuEntry> buttons = new ArrayList<>();
        for (PartySetting setting : PartySetting.values()) {
            boolean on = party.get().has(setting);
            Component label = this.messages.text(
                    on ? "party.menu.setting-on" : "party.menu.setting-off", this.messages.text(setting.messageKey()));
            buttons.add(guarded(
                    label,
                    on ? Material.LIME_DYE : Material.GRAY_DYE,
                    clicker -> this.control.afterwards(
                            clicker, this.control.set(clicker, setting, !on), () -> this.openSettings(clicker))));
        }
        submenu(player, "party.menu.settings", List.of(), buttons, this::open);
    }

    private void confirmLeave(Player player) {
        List<MenuEntry> buttons = List.of(button("party.menu.leave-now", Material.OAK_DOOR, "", this.control::leave));
        submenu(
                player,
                "party.menu.leave",
                List.of(this.messages.text("party.menu.leave-question")),
                buttons,
                this::open);
    }

    /** What the player loses, with a button to join anyway. */
    void confirmJoin(Player player, List<Component> warnings, String inviter) {
        List<MenuEntry> buttons = List.of(button("party.menu.accept-anyway", Material.LIME_DYE, "", clicker -> {
            this.control.accept(clicker, inviter, true, this::confirmJoin);
        }));
        submenu(player, "party.menu.title", warnings, buttons, this::open);
    }
    // endregion

    private void submenu(
            Player player, String titleKey, List<Component> text, List<MenuEntry> buttons, Consumer<Player> back) {
        Menu.Builder menu = Menu.list(this.messages.text(titleKey)).buttons(buttons);
        text.forEach(menu::text);
        this.menus.show(player, menu.back(back).build());
    }

    private Component name(PartyMember member) {
        return this.names.of(member.id(), member.name());
    }

    private MenuEntry button(String key, Material icon, Object value, Consumer<Player> onClick) {
        return guarded(this.messages.text(key, value), icon, onClick);
    }

    /** The menu may be older than the rights of the player. */
    private MenuEntry guarded(Component label, Material icon, Consumer<Player> onClick) {
        return MenuEntry.of(label, icon, clicker -> {
            if (clicker.hasPermission(Parties.PERMISSION)) onClick.accept(clicker);
            else this.messages.send(clicker, "common.no-permission");
        });
    }
}
