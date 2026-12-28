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

import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.network.ServerNames;
import de.datenente.cyberente.network.Whereabouts;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * What players do with command and menu: finds out who is meant and tells the player what does not work. What worked is
 * told to everybody by {@link PartyDisplay}. All methods run on the player's thread.
 */
final class PartyControl {

    /** One of {@link PartyActions} with another member. */
    @FunctionalInterface
    interface MemberAction {
        CompletableFuture<Optional<PartyProblem>> run(Person actor, UUID target);
    }

    /** Asks the other plugins what a player would lose. */
    @FunctionalInterface
    interface Warnings {
        List<Component> of(Player player);
    }

    /** Asks a player who cannot click on chat. */
    @FunctionalInterface
    interface ConfirmDialog {
        void open(Player player, List<Component> warnings, String inviter);
    }

    /** Like in the chat. */
    static final int MAX_CHAT_LENGTH = 256;

    private static final CompletableFuture<Boolean> FAILED = CompletableFuture.completedFuture(false);

    private final Parties parties;
    private final PartyBook book;
    private final PartyActions actions;
    private final Whereabouts whereabouts;
    private final Warnings warnings;
    private final BedrockPlayers bedrockPlayers;
    private final TaskScheduler scheduler;
    private final PlayerNames names;
    private final Messages messages;

    PartyControl(
            Parties parties,
            PartyBook book,
            PartyActions actions,
            Whereabouts whereabouts,
            Warnings warnings,
            BedrockPlayers bedrockPlayers,
            TaskScheduler scheduler,
            PlayerNames names,
            Messages messages) {
        this.parties = parties;
        this.book = book;
        this.actions = actions;
        this.whereabouts = whereabouts;
        this.warnings = warnings;
        this.bedrockPlayers = bedrockPlayers;
        this.scheduler = scheduler;
        this.names = names;
        this.messages = messages;
    }

    /** Whether the parties are there; tells the player if not. */
    boolean isReady(Player player) {
        if (this.parties.isReady()) return true;
        this.messages.send(player, "common.database-unavailable");
        return false;
    }

    // region Join and leave
    CompletableFuture<Boolean> invite(Player player, String name) {
        Optional<Person> target = this.whereabouts.find(name);
        if (target.isEmpty()) {
            this.messages.send(player, "common.player-offline", name);
            return FAILED;
        }
        return report(player, target.get().name(), this.actions.invite(Person.of(player), target.get()));
    }

    /**
     * Asks first if the player would lose something.
     *
     * @param inviter null for the newest invitation
     */
    void accept(Player player, @Nullable String inviter, boolean confirmed, ConfirmDialog dialog) {
        Optional<PartyInvite> invite = findInvite(player, inviter);
        if (invite.isEmpty()) return;
        boolean inParty = this.book
                .of(player.getUniqueId())
                .filter(party -> party.members().size() > 1)
                .isPresent();
        if (inParty) {
            this.messages.send(player, PartyProblem.LEAVE_FIRST.messageKey());
            return;
        }
        String name = invite.get().inviter().name();
        List<Component> losses = confirmed ? List.of() : this.warnings.of(player);
        if (losses.isEmpty()) {
            report(
                    player,
                    name,
                    this.actions.accept(Person.of(player), invite.get().party()));
        } else if (this.bedrockPlayers.isBedrock(player)) {
            dialog.open(player, losses, name);
        } else {
            losses.forEach(player::sendMessage);
            player.sendMessage(this.messages
                    .text("party.button.accept-anyway")
                    .clickEvent(ClickEvent.runCommand("/party accept " + name + " " + PartyCommand.CONFIRM)));
        }
    }

    void deny(Player player, @Nullable String inviter) {
        findInvite(player, inviter)
                .ifPresent(invite ->
                        report(player, invite.inviter().name(), this.actions.deny(Person.of(player), invite.party())));
    }

    private Optional<PartyInvite> findInvite(Player player, @Nullable String inviter) {
        if (!isReady(player)) return Optional.empty();
        Optional<PartyInvite> found = this.book.invitesFor(player.getUniqueId()).stream()
                .filter(invite -> inviter == null || invite.inviter().name().equalsIgnoreCase(inviter))
                .findFirst();
        if (found.isEmpty()) this.messages.send(player, PartyProblem.NO_INVITE.messageKey());
        return found;
    }

    void leave(Player player) {
        report(player, player.getName(), this.actions.leave(Person.of(player)));
    }
    // endregion

    // region Members and settings
    CompletableFuture<Boolean> withMember(Player player, String name, MemberAction action) {
        if (!isReady(player)) return FAILED;
        Optional<Party> party = this.book.of(player.getUniqueId());
        Optional<PartyMember> member = party.flatMap(found -> found.member(name));
        if (member.isEmpty()) {
            PartyProblem problem = party.isEmpty() ? PartyProblem.NO_PARTY : PartyProblem.NOT_A_MEMBER;
            this.messages.send(player, problem.messageKey(), name);
            return FAILED;
        }
        return report(
                player,
                member.get().name(),
                action.run(Person.of(player), member.get().id()));
    }

    CompletableFuture<Boolean> set(Player player, PartySetting setting, boolean on) {
        return report(player, player.getName(), this.actions.set(Person.of(player), setting, on));
    }

    CompletableFuture<Boolean> toggleFollow(Player player) {
        if (!isReady(player)) return FAILED;
        boolean follows = this.book
                .of(player.getUniqueId())
                .flatMap(party -> party.member(player.getUniqueId()))
                .filter(PartyMember::follows)
                .isPresent();
        return follow(player, !follows);
    }

    CompletableFuture<Boolean> follow(Player player, boolean follows) {
        return report(player, player.getName(), this.actions.follow(Person.of(player), follows))
                .thenApply(worked -> {
                    if (worked) this.messages.send(player, follows ? "party.follow.on" : "party.follow.off");
                    return worked;
                });
    }

    void chat(Player player, String text) {
        String shortText = text.substring(0, Math.min(text.length(), MAX_CHAT_LENGTH));
        report(player, player.getName(), this.actions.chat(Person.of(player), shortText));
    }
    // endregion

    // region List
    void list(Player player) {
        if (!isReady(player)) return;
        Optional<Party> party = this.book.of(player.getUniqueId());
        if (party.isEmpty()) {
            this.messages.send(player, PartyProblem.NO_PARTY.messageKey());
            return;
        }
        player.sendMessage(new ChatList(this.messages)
                .title(this.messages.text(
                        "party.list.header", party.get().members().size(), PartyRules.MAX_MEMBERS)));
        describe(party.get()).forEach(player::sendMessage);
    }

    /** A line per member, the leader first. */
    List<Component> describe(Party party) {
        return party.members().stream()
                .sorted(Comparator.comparing(PartyMember::role))
                .map(this::describe)
                .toList();
    }

    private Component describe(PartyMember member) {
        Component name = this.names.of(member.id(), member.name());
        Component role = this.messages.text(member.role().messageKey());
        return this.whereabouts
                .serverOf(member.id())
                .map(server -> this.messages.text("party.list.online", name, role, ServerNames.shown(server)))
                .orElseGet(() -> this.messages.text("party.list.offline", name, role));
    }
    // endregion

    /** @return whether it worked, on a database thread */
    private CompletableFuture<Boolean> report(
            Player player, String name, CompletableFuture<Optional<PartyProblem>> answer) {
        return answer.handle((problem, error) -> {
            if (error != null) this.messages.send(player, "common.database-unavailable");
            else problem.ifPresent(found -> this.messages.send(player, found.messageKey(), name));
            return error == null && problem.isEmpty();
        });
    }

    /** Runs something for the player when {@code done} has worked. */
    void afterwards(Player player, CompletableFuture<Boolean> done, Runnable next) {
        done.thenAccept(worked -> {
            if (worked) this.scheduler.runOn(player, next, null);
        });
    }
}
