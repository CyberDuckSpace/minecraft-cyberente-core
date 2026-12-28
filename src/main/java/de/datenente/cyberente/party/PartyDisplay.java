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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** Tells the players of this server what happened in their parties, on whatever server it was. */
final class PartyDisplay {

    /** An event with everybody who should read it. */
    private record Line(PartyEvent event, Set<UUID> players) {}

    private final PartyBook book;
    private final Network network;
    private final BedrockPlayers bedrockPlayers;
    private final PartyMenu menu;
    private final TaskScheduler scheduler;
    private final PlayerNames names;
    private final Messages messages;

    PartyDisplay(
            PartyBook book,
            Network network,
            BedrockPlayers bedrockPlayers,
            PartyMenu menu,
            TaskScheduler scheduler,
            PlayerNames names,
            Messages messages) {
        this.book = book;
        this.network = network;
        this.bedrockPlayers = bedrockPlayers;
        this.menu = menu;
        this.scheduler = scheduler;
        this.names = names;
        this.messages = messages;
    }

    /** From any thread; keeps the order. */
    void show(List<PartyEvent> events, Map<UUID, PartyChange> changes) {
        List<Line> lines = new ArrayList<>();
        // Who has left reads nothing of what came after it
        Map<UUID, Set<UUID>> gone = new HashMap<>();
        for (PartyEvent event : events) {
            if (event.kind() == null) continue;
            Set<UUID> readers = new HashSet<>(readers(event, changes.get(event.party())));
            readers.removeAll(gone.getOrDefault(event.party(), Set.of()));
            lines.add(new Line(event, readers));
            if (event.isGone()) {
                gone.computeIfAbsent(event.party(), party -> new HashSet<>())
                        .add(event.target().id());
            }
        }
        if (!lines.isEmpty()) this.scheduler.runGlobal(() -> lines.forEach(this::show));
    }

    private Set<UUID> readers(PartyEvent event, @Nullable PartyChange change) {
        if (event.kind() == PartyEventKind.SWITCH) return followersElsewhere(event);
        if (change != null) return change.players();
        return this.book
                .party(event.party())
                .map(party -> party.members().stream().map(PartyMember::id).collect(Collectors.toSet()))
                .orElseGet(Set::of);
    }

    /** Those who are not on the server the leader leaves (they come along) or goes to. */
    private Set<UUID> followersElsewhere(PartyEvent event) {
        String here = this.network.serverName();
        boolean concerned =
                event.target() != null && !here.equals(event.target().name()) && !here.equals(event.text());
        Optional<Party> party = concerned ? this.book.party(event.party()) : Optional.empty();
        return party.stream()
                .flatMap(found -> found.members().stream())
                .filter(member -> member.follows() && member.role() != PartyRole.LEADER)
                .map(PartyMember::id)
                .collect(Collectors.toSet());
    }

    private void show(Line line) {
        PartyEvent event = line.event();
        Set<UUID> readers = new HashSet<>(line.players());
        if (event.target() != null && event.kind().forTarget() != null) {
            readers.remove(event.target().id());
            Player target = Bukkit.getPlayer(event.target().id());
            if (target != null) tellTarget(target, event);
        }
        if (event.kind().forAll() == null) return;
        Component text = text(event.kind().forAll(), event);
        for (UUID reader : readers) {
            Player player = Bukkit.getPlayer(reader);
            if (player == null) continue;
            boolean switched = event.kind() == PartyEventKind.SWITCH;
            player.sendMessage(switched ? text.append(comeAlong(player, event.text())) : text);
        }
    }

    private void tellTarget(Player target, PartyEvent event) {
        Component text = text(event.kind().forTarget(), event);
        if (event.kind() != PartyEventKind.INVITED || event.actor() == null) {
            target.sendMessage(text);
            return;
        }
        String name = event.actor().name();
        target.sendMessage(text);
        // Side by side, not one in the other: the click would be passed on
        target.sendMessage(Component.textOfChildren(
                button("party.button.accept", ClickEvent.runCommand("/party accept " + name)),
                Component.space(),
                button("party.button.deny", ClickEvent.runCommand("/party deny " + name))));
        // Bedrock clients cannot click on chat
        if (this.bedrockPlayers.isBedrock(target)) {
            this.scheduler.runOn(target, () -> this.menu.open(target), null);
        }
    }

    /** Also works without the permission for {@code /server}. */
    private Component comeAlong(Player reader, String server) {
        if (this.bedrockPlayers.isBedrock(reader)) return this.messages.text("party.event.switch-command");
        ClickEvent click = ClickEvent.callback(
                audience -> {
                    if (!(audience instanceof Player player)) return;
                    this.scheduler.runOn(player, () -> this.network.switchTo(player, server), null);
                },
                ClickCallback.Options.builder()
                        .uses(ClickCallback.UNLIMITED_USES)
                        .build());
        return Component.space().append(button("party.button.come-along", click));
    }

    private Component button(String key, ClickEvent click) {
        return this.messages.text(key).clickEvent(click);
    }

    private Component text(String key, PartyEvent event) {
        return this.messages.text(key, name(event.actor()), name(event.target()), detail(event));
    }

    private Object detail(PartyEvent event) {
        boolean setting = event.kind() == PartyEventKind.SETTING_ON || event.kind() == PartyEventKind.SETTING_OFF;
        if (!setting) return event.text();
        return PartySetting.ofName(event.text())
                .<Object>map(found -> this.messages.text(found.messageKey()))
                .orElse(event.text());
    }

    private Component name(@Nullable Person person) {
        return person == null ? Component.text("?") : this.names.of(person.id(), person.name());
    }
}
