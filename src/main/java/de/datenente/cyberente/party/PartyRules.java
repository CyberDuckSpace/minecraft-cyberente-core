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

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Who may do what in a party. Only looks at the values, changes nothing. */
final class PartyRules {

    static final int MAX_MEMBERS = 8;

    static final Duration INVITE_TIME = Duration.ofSeconds(60);

    /** Long enough for a restart of the server or of the player's computer. */
    static final Duration OFFLINE_TIME = Duration.ofMinutes(30);

    private PartyRules() {}

    /** @param targetPartySize members of the party the target is in, 0 without one */
    static Optional<PartyProblem> invite(PartyState state, UUID actor, UUID target, int targetPartySize) {
        Party party = state.party();
        if (!party.leads(actor) && !(party.contains(actor) && party.has(PartySetting.INVITES))) {
            return Optional.of(PartyProblem.NOT_ALLOWED);
        }
        if (party.contains(target)) return Optional.of(PartyProblem.ALREADY_A_MEMBER);
        Optional<PartyProblem> elsewhere = inviteFirst(actor, target, targetPartySize);
        if (elsewhere.isPresent()) return elsewhere;
        if (state.invite(target).isPresent()) return Optional.of(PartyProblem.ALREADY_INVITED);
        // Every invitation holds a place, so nobody accepts in vain
        if (party.members().size() + state.openInvites() >= MAX_MEMBERS) return Optional.of(PartyProblem.FULL);
        return Optional.empty();
    }

    /** The invitation that creates the party. */
    static Optional<PartyProblem> inviteFirst(UUID actor, UUID target, int targetPartySize) {
        if (actor.equals(target)) return Optional.of(PartyProblem.SELF);
        // Alone in a party means waiting for an answer: such a party ends when its player joins another one
        return targetPartySize > 1 ? Optional.of(PartyProblem.IN_ANOTHER_PARTY) : Optional.empty();
    }

    /** @param ownPartySize members of the party the player is in, 0 without one */
    static Optional<PartyProblem> accept(PartyState state, UUID player, int ownPartySize) {
        if (ownPartySize > 1) return Optional.of(PartyProblem.LEAVE_FIRST);
        boolean open = state.invite(player)
                .filter(invite -> invite.isOpen(System.nanoTime()))
                .isPresent();
        if (!open) return Optional.of(PartyProblem.NO_INVITE);
        if (state.party().members().size() >= MAX_MEMBERS) return Optional.of(PartyProblem.FULL);
        return Optional.empty();
    }

    /** Co-leaders kick members, the leader everybody. */
    static Optional<PartyProblem> kick(Party party, UUID actor, UUID target) {
        if (!party.leads(actor)) return Optional.of(PartyProblem.NOT_ALLOWED);
        if (actor.equals(target)) return Optional.of(PartyProblem.SELF);
        Optional<PartyMember> member = party.member(target);
        if (member.isEmpty()) return Optional.of(PartyProblem.NOT_A_MEMBER);
        boolean allowed = party.isLeader(actor) || !member.get().role().leads();
        return allowed ? Optional.empty() : Optional.of(PartyProblem.ONLY_LEADER);
    }

    static Optional<PartyProblem> promote(Party party, UUID actor, UUID target) {
        return changeRole(party, actor, target)
                .or(() -> party.leads(target) ? Optional.of(PartyProblem.ALREADY_CO_LEADER) : Optional.empty());
    }

    static Optional<PartyProblem> demote(Party party, UUID actor, UUID target) {
        return changeRole(party, actor, target)
                .or(() -> party.leads(target) ? Optional.empty() : Optional.of(PartyProblem.NOT_CO_LEADER));
    }

    static Optional<PartyProblem> transfer(Party party, UUID actor, UUID target) {
        return changeRole(party, actor, target);
    }

    private static Optional<PartyProblem> changeRole(Party party, UUID actor, UUID target) {
        if (!party.isLeader(actor)) return Optional.of(PartyProblem.ONLY_LEADER);
        if (actor.equals(target)) return Optional.of(PartyProblem.SELF);
        return party.contains(target) ? Optional.empty() : Optional.of(PartyProblem.NOT_A_MEMBER);
    }

    static Optional<PartyProblem> changeSettings(Party party, UUID actor) {
        return party.leads(actor) ? Optional.empty() : Optional.of(PartyProblem.NOT_ALLOWED);
    }

    /**
     * Who leads after the leader is gone: the co-leader who is there longest, else the member.
     *
     * @param remaining who joined first comes first; not empty
     */
    static PartyMember successor(List<PartyMember> remaining) {
        return remaining.stream()
                .filter(member -> member.role().leads())
                .findFirst()
                .orElseGet(remaining::getFirst);
    }

    /** One player alone is no party, unless somebody can still join. */
    static boolean isOver(int members, int openInvites) {
        return members == 0 || (members == 1 && openInvites == 0);
    }
}
