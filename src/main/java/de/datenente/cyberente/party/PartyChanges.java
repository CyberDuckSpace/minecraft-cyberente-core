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

import de.datenente.cyberente.network.Person;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.hibernate.Session;
import org.jspecify.annotations.Nullable;

/**
 * All changes of a party. Each is one transaction: lock the party, ask the {@link PartyRules} with what is in the database
 * now, change it and write the event for the servers. So two servers can change the same party at once.
 *
 * <p>The answer is empty if it worked; before a problem nothing is written.
 */
final class PartyChanges {

    private static final String NO_TEXT = "";

    private final PartyTables tables;

    PartyChanges(PartyTables tables) {
        this.tables = tables;
    }

    /** The party of a player, locked. */
    private Optional<PartyState> lockPartyOf(Session session, UUID player) {
        return this.tables
                .partyOf(session, player)
                .flatMap(party -> this.tables.lock(session, party))
                // Kicked while waiting for the lock
                .filter(state -> state.party().contains(player));
    }

    /** Locks the party of the player and runs {@code action} if {@code rule} has no problem with it. */
    private Optional<PartyProblem> change(
            Session session,
            Person actor,
            Function<PartyState, Optional<PartyProblem>> rule,
            Consumer<PartyState> action) {
        Optional<PartyState> own = lockPartyOf(session, actor.id());
        if (own.isEmpty()) return Optional.of(PartyProblem.NO_PARTY);
        Optional<PartyProblem> problem = rule.apply(own.get());
        if (problem.isEmpty()) action.accept(own.get());
        return problem;
    }

    // region Join
    /** Creates the party if the player has none. */
    Optional<PartyProblem> invite(Session session, Person inviter, Person target) {
        Optional<PartyState> own = lockPartyOf(session, inviter.id());
        int targetPartySize = this.tables.partySizeOf(session, target.id());
        Optional<PartyProblem> problem = own.isPresent()
                ? PartyRules.invite(own.get(), inviter.id(), target.id(), targetPartySize)
                : PartyRules.inviteFirst(inviter.id(), target.id(), targetPartySize);
        if (problem.isPresent()) return problem;
        UUID party = own.map(state -> state.party().id()).orElseGet(() -> create(session, inviter));
        this.tables.addInvite(session, party, target, inviter);
        this.tables.addEvent(session, party, PartyEventKind.INVITED, inviter, target, NO_TEXT);
        return Optional.empty();
    }

    private UUID create(Session session, Person leader) {
        UUID party = UUID.randomUUID();
        this.tables.addParty(session, party);
        this.tables.addMember(session, party, leader, PartyRole.LEADER);
        return party;
    }

    /** A party in which the player waits alone is given up for it. */
    Optional<PartyProblem> accept(Session session, Person player, UUID party) {
        Optional<PartyState> own = lockPartyOf(session, player.id());
        Optional<PartyState> state = this.tables.lock(session, party);
        if (state.isEmpty()) return Optional.of(PartyProblem.NO_INVITE);
        int ownSize = own.map(mine -> mine.party().members().size()).orElse(0);
        Optional<PartyProblem> problem = PartyRules.accept(state.get(), player.id(), ownSize);
        if (problem.isPresent()) return problem;
        own.ifPresent(mine -> dissolve(session, mine.party().id()));
        this.tables.removeInvite(session, party, player.id());
        this.tables.addMember(session, party, player, PartyRole.MEMBER);
        Person leader = state.get().party().leader().person();
        this.tables.addEvent(session, party, PartyEventKind.JOINED, leader, player, NO_TEXT);
        return Optional.empty();
    }

    Optional<PartyProblem> deny(Session session, Person player, UUID party) {
        Optional<PartyState> state = this.tables.lock(session, party);
        Optional<PartyInvite> invite =
                state.flatMap(found -> found.invite(player.id())).filter(found -> found.isOpen(System.nanoTime()));
        if (invite.isEmpty()) return Optional.of(PartyProblem.NO_INVITE);
        this.tables.answerInvite(session, party, player.id());
        this.tables.addEvent(session, party, PartyEventKind.DENIED, invite.get().inviter(), player, NO_TEXT);
        int open = state.get().openInvites() - 1;
        if (PartyRules.isOver(state.get().party().members().size(), open)) dissolve(session, party);
        return Optional.empty();
    }
    // endregion

    // region Leave
    Optional<PartyProblem> leave(Session session, Person player) {
        return change(session, player, state -> Optional.empty(), state -> {
            remove(session, state, Set.of(player.id()), PartyEventKind.LEFT, null);
        });
    }

    Optional<PartyProblem> kick(Session session, Person actor, UUID target) {
        return change(session, actor, state -> PartyRules.kick(state.party(), actor.id(), target), state -> {
            remove(session, state, Set.of(target), PartyEventKind.KICKED, actor);
        });
    }

    private void remove(
            Session session, PartyState state, Set<UUID> gone, PartyEventKind kind, @Nullable Person actor) {
        UUID party = state.party().id();
        List<PartyMember> remaining = new ArrayList<>();
        for (PartyMember member : state.party().members()) {
            if (!gone.contains(member.id())) {
                remaining.add(member);
                continue;
            }
            this.tables.removeMember(session, member.id());
            this.tables.addEvent(session, party, kind, actor, member.person(), NO_TEXT);
        }
        if (PartyRules.isOver(remaining.size(), state.openInvites())) {
            dissolve(session, party);
        } else if (gone.contains(state.party().leader().id())) {
            PartyMember successor = PartyRules.successor(remaining);
            this.tables.setRole(session, successor.id(), PartyRole.LEADER);
            this.tables.addEvent(session, party, PartyEventKind.LEADER, null, successor.person(), NO_TEXT);
        }
    }

    private void dissolve(Session session, UUID party) {
        this.tables.removeParty(session, party);
        this.tables.addEvent(session, party, PartyEventKind.DISSOLVED, null, null, NO_TEXT);
    }

    /**
     * Removes old invitations and, if wanted, players who were offline for too long. Any number of servers can do that at
     * once, only the first finds something.
     */
    void tidy(Session session, UUID party, boolean removeOffline) {
        Optional<PartyState> state = this.tables.lock(session, party);
        if (state.isEmpty()) return;
        for (PartyInvite old : this.tables.removeOldInvites(session, party)) {
            this.tables.addEvent(session, party, PartyEventKind.EXPIRED, old.inviter(), old.player(), NO_TEXT);
        }
        Set<UUID> offline = removeOffline ? this.tables.offline(session, party) : Set.of();
        remove(session, state.get(), offline, PartyEventKind.TIMED_OUT, null);
    }
    // endregion

    // region Roles and settings
    Optional<PartyProblem> promote(Session session, Person actor, UUID target) {
        return change(session, actor, state -> PartyRules.promote(state.party(), actor.id(), target), state -> {
            setRole(session, state.party(), target, PartyRole.CO_LEADER, PartyEventKind.PROMOTED, actor);
        });
    }

    Optional<PartyProblem> demote(Session session, Person actor, UUID target) {
        return change(session, actor, state -> PartyRules.demote(state.party(), actor.id(), target), state -> {
            setRole(session, state.party(), target, PartyRole.MEMBER, PartyEventKind.DEMOTED, actor);
        });
    }

    /** The old leader stays as co-leader. */
    Optional<PartyProblem> transfer(Session session, Person actor, UUID target) {
        return change(session, actor, state -> PartyRules.transfer(state.party(), actor.id(), target), state -> {
            this.tables.setRole(session, actor.id(), PartyRole.CO_LEADER);
            setRole(session, state.party(), target, PartyRole.LEADER, PartyEventKind.LEADER, actor);
        });
    }

    private void setRole(Session session, Party party, UUID target, PartyRole role, PartyEventKind kind, Person actor) {
        this.tables.setRole(session, target, role);
        Person person = party.member(target).map(PartyMember::person).orElse(null);
        this.tables.addEvent(session, party.id(), kind, actor, person, NO_TEXT);
    }

    Optional<PartyProblem> set(Session session, Person actor, PartySetting setting, boolean on) {
        return change(session, actor, state -> PartyRules.changeSettings(state.party(), actor.id()), state -> {
            Party party = state.party();
            this.tables.setSettings(session, party.id(), PartySetting.with(party.settings(), setting, on));
            PartyEventKind kind = on ? PartyEventKind.SETTING_ON : PartyEventKind.SETTING_OFF;
            this.tables.addEvent(session, party.id(), kind, actor, null, setting.name());
        });
    }

    Optional<PartyProblem> follow(Session session, Person player, boolean follows) {
        return change(session, player, state -> Optional.empty(), state -> {
            this.tables.setFollows(session, player.id(), follows);
            this.tables.addEvent(session, state.party().id(), PartyEventKind.FOLLOW, player, null, NO_TEXT);
        });
    }
    // endregion

    // region Messages, change nothing
    Optional<PartyProblem> chat(Session session, Person player, String text) {
        Optional<UUID> party = this.tables.partyOf(session, player.id());
        if (party.isEmpty()) return Optional.of(PartyProblem.NO_PARTY);
        this.tables.addEvent(session, party.get(), PartyEventKind.CHAT, player, null, text);
        return Optional.empty();
    }

    /** @param from name of the server the leader leaves, {@code to} where the leader goes */
    Optional<PartyProblem> switched(Session session, Person leader, String from, String to) {
        Optional<UUID> party = this.tables.partyOf(session, leader.id());
        if (party.isEmpty()) return Optional.of(PartyProblem.NO_PARTY);
        this.tables.addEvent(session, party.get(), PartyEventKind.SWITCH, leader, new Person(leader.id(), from), to);
        return Optional.empty();
    }
    // endregion
}
