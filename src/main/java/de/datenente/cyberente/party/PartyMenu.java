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

import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.Whereabouts;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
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
    private final MenuDialogs dialogs;
    private final PlayerNames names;
    private final Messages messages;

    PartyMenu(
            PartyBook book,
            PartyActions actions,
            PartyControl control,
            Whereabouts whereabouts,
            Network network,
            MenuDialogs dialogs,
            PlayerNames names,
            Messages messages) {
        this.book = book;
        this.actions = actions;
        this.control = control;
        this.whereabouts = whereabouts;
        this.network = network;
        this.dialogs = dialogs;
        this.names = names;
        this.messages = messages;
    }

    // region Main menu
    void open(Player player) {
        if (!this.control.isReady(player)) return;
        UUID id = player.getUniqueId();
        Optional<Party> party = this.book.of(id);
        List<Component> text = new ArrayList<>();
        List<ActionButton> buttons = new ArrayList<>();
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
            text.add(this.messages.text("party.menu.none"));
            buttons.add(button("party.menu.invite", Material.PLAYER_HEAD, "", this::openInvite));
        } else {
            text.addAll(this.control.describe(party.get()));
            addButtons(buttons, party.get(), id);
        }
        this.dialogs.show(
                player,
                this.messages.text("party.menu.title"),
                body(text),
                List.of(),
                buttons,
                MenuDialogs.COLUMNS,
                null);
    }

    private void addButtons(List<ActionButton> buttons, Party party, UUID player) {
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
        List<ActionButton> buttons = this.whereabouts.names().stream()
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

    private void openMembers(Player player) {
        List<ActionButton> buttons = this.book.of(player.getUniqueId()).stream()
                .flatMap(party -> party.members().stream())
                .filter(member -> !member.id().equals(player.getUniqueId()))
                .map(member -> button("party.menu.name", Material.PLAYER_HEAD, name(member), clicker -> {
                    this.openMember(clicker, member.id());
                }))
                .toList();
        if (buttons.isEmpty()) this.messages.send(player, "party.menu.alone");
        else submenu(player, "party.menu.members", List.of(), buttons, this::open);
    }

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
        List<ActionButton> buttons = new ArrayList<>();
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
        if (buttons.isEmpty()) this.messages.send(player, PartyProblem.ONLY_LEADER.messageKey());
        else
            submenu(
                    player,
                    "party.menu.members",
                    List.of(this.messages.text("party.menu.name", name(member.get()))),
                    buttons,
                    this::openMembers);
    }

    private ActionButton member(String key, Material icon, String name, PartyControl.MemberAction action) {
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
        List<ActionButton> buttons = new ArrayList<>();
        for (PartySetting setting : PartySetting.values()) {
            boolean on = party.get().has(setting);
            Component label = this.messages.text(
                    on ? "party.menu.setting-on" : "party.menu.setting-off", this.messages.text(setting.messageKey()));
            buttons.add(this.dialogs.button(
                    label,
                    on ? Material.LIME_DYE : Material.GRAY_DYE,
                    (clicker, view) -> this.control.afterwards(
                            clicker, this.control.set(clicker, setting, !on), () -> this.openSettings(clicker))));
        }
        submenu(player, "party.menu.settings", List.of(), buttons, this::open);
    }

    private void confirmLeave(Player player) {
        List<ActionButton> buttons =
                List.of(button("party.menu.leave-now", Material.OAK_DOOR, "", this.control::leave));
        submenu(
                player,
                "party.menu.leave",
                List.of(this.messages.text("party.menu.leave-question")),
                buttons,
                this::open);
    }

    /** What the player loses, with a button to join anyway. */
    void confirmJoin(Player player, List<Component> warnings, String inviter) {
        List<ActionButton> buttons = List.of(button("party.button.accept-anyway", Material.LIME_DYE, "", clicker -> {
            this.control.accept(clicker, inviter, true, this::confirmJoin);
        }));
        submenu(player, "party.menu.title", warnings, buttons, this::open);
    }
    // endregion

    private void submenu(
            Player player, String titleKey, List<Component> text, List<ActionButton> buttons, Consumer<Player> back) {
        this.dialogs.showSubmenu(player, titleKey, body(text), List.of(), buttons, MenuDialogs.COLUMNS, back);
    }

    private Component name(PartyMember member) {
        return this.names.of(member.id(), member.name());
    }

    private ActionButton button(String key, Material icon, Object value, Consumer<Player> onClick) {
        return this.dialogs.button(this.messages.text(key, value), icon, (clicker, view) -> onClick.accept(clicker));
    }

    private static List<DialogBody> body(List<Component> text) {
        return text.stream().<DialogBody>map(DialogBody::plainMessage).toList();
    }
}
