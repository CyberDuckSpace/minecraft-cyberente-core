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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.network.Person;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PartyRulesTest {

    private static final Optional<PartyProblem> FINE = Optional.empty();

    private final PartyMember leader = member("Lea", PartyRole.LEADER);
    private final PartyMember coLeader = member("Cora", PartyRole.CO_LEADER);
    private final PartyMember member = member("Mia", PartyRole.MEMBER);
    private final UUID stranger = UUID.randomUUID();
    private final Party party = party(this.leader, this.member, this.coLeader);

    static PartyMember member(String name, PartyRole role) {
        return new PartyMember(UUID.randomUUID(), name, role, true);
    }

    static Party party(PartyMember... members) {
        return new Party(UUID.randomUUID(), List.of(members), PartySetting.standard());
    }

    private static Optional<PartyProblem> problem(PartyProblem problem) {
        return Optional.of(problem);
    }

    private PartyInvite invite(UUID player, boolean answered, Duration left) {
        return new PartyInvite(
                this.party.id(),
                new Person(player, "Ina"),
                this.leader.person(),
                answered,
                System.nanoTime() + left.toNanos());
    }

    private Optional<PartyProblem> invite(PartyMember actor, UUID target) {
        return PartyRules.invite(new PartyState(this.party, List.of()), actor.id(), target, 0);
    }

    // region Invitations
    @Test
    void leadersInvite() {
        assertEquals(FINE, invite(this.leader, this.stranger));
        assertEquals(FINE, invite(this.coLeader, this.stranger));
        assertEquals(problem(PartyProblem.NOT_ALLOWED), invite(this.member, this.stranger));
        assertEquals(problem(PartyProblem.ALREADY_A_MEMBER), invite(this.leader, this.member.id()));
    }

    @Test
    void everybodyInvitesIfItIsOn() {
        Set<PartySetting> settings = PartySetting.with(this.party.settings(), PartySetting.INVITES, true);
        PartyState open = new PartyState(new Party(this.party.id(), this.party.members(), settings), List.of());
        assertEquals(FINE, PartyRules.invite(open, this.member.id(), this.stranger, 0));
        assertEquals(problem(PartyProblem.NOT_ALLOWED), PartyRules.invite(open, this.stranger, UUID.randomUUID(), 0));
    }

    @Test
    void whoIsInAPartyIsNotInvited() {
        UUID lea = this.leader.id();
        assertEquals(problem(PartyProblem.IN_ANOTHER_PARTY), PartyRules.inviteFirst(lea, this.stranger, 2));
        assertEquals(FINE, PartyRules.inviteFirst(lea, this.stranger, 1));
        assertEquals(problem(PartyProblem.SELF), PartyRules.inviteFirst(lea, lea, 0));
    }

    @Test
    void nobodyIsAskedAgainAtOnce() {
        for (boolean answered : List.of(true, false)) {
            PartyState state =
                    new PartyState(this.party, List.of(invite(this.stranger, answered, Duration.ofSeconds(9))));
            assertEquals(
                    problem(PartyProblem.ALREADY_INVITED),
                    PartyRules.invite(state, this.leader.id(), this.stranger, 0));
        }
    }

    @Test
    void openInvitationsHoldAPlace() {
        List<PartyInvite> invites = new ArrayList<>();
        for (int i = this.party.members().size(); i < PartyRules.MAX_MEMBERS; i++) {
            PartyState state = new PartyState(this.party, invites);
            assertEquals(FINE, PartyRules.invite(state, this.leader.id(), this.stranger, 0));
            invites.add(invite(UUID.randomUUID(), false, Duration.ofSeconds(9)));
        }
        PartyState full = new PartyState(this.party, invites);
        assertEquals(problem(PartyProblem.FULL), PartyRules.invite(full, this.leader.id(), this.stranger, 0));
        invites.set(0, invite(UUID.randomUUID(), true, Duration.ofSeconds(9)));
        PartyState denied = new PartyState(this.party, invites);
        assertEquals(FINE, PartyRules.invite(denied, this.leader.id(), this.stranger, 0));
    }

    @Test
    void onlyOpenInvitationsAreAccepted() {
        PartyState open = new PartyState(this.party, List.of(invite(this.stranger, false, Duration.ofSeconds(9))));
        assertEquals(FINE, PartyRules.accept(open, this.stranger, 0));
        assertEquals(FINE, PartyRules.accept(open, this.stranger, 1));
        assertEquals(problem(PartyProblem.LEAVE_FIRST), PartyRules.accept(open, this.stranger, 2));
        assertEquals(problem(PartyProblem.NO_INVITE), PartyRules.accept(open, UUID.randomUUID(), 0));
        PartyState denied = new PartyState(this.party, List.of(invite(this.stranger, true, Duration.ofSeconds(9))));
        assertEquals(problem(PartyProblem.NO_INVITE), PartyRules.accept(denied, this.stranger, 0));
        PartyState old = new PartyState(this.party, List.of(invite(this.stranger, false, Duration.ofSeconds(-1))));
        assertEquals(problem(PartyProblem.NO_INVITE), PartyRules.accept(old, this.stranger, 0));
    }

    @Test
    void nobodyGetsIntoAFullParty() {
        PartyMember[] members = new PartyMember[PartyRules.MAX_MEMBERS];
        members[0] = this.leader;
        for (int i = 1; i < members.length; i++) members[i] = member("M" + i, PartyRole.MEMBER);
        PartyState full = new PartyState(party(members), List.of(invite(this.stranger, false, Duration.ofSeconds(9))));
        assertEquals(problem(PartyProblem.FULL), PartyRules.accept(full, this.stranger, 0));
    }
    // endregion

    // region Members
    @Test
    void coLeadersKickOnlyMembers() {
        assertEquals(FINE, PartyRules.kick(this.party, this.leader.id(), this.coLeader.id()));
        assertEquals(FINE, PartyRules.kick(this.party, this.coLeader.id(), this.member.id()));
        assertEquals(
                problem(PartyProblem.ONLY_LEADER), PartyRules.kick(this.party, this.coLeader.id(), this.leader.id()));
        assertEquals(
                problem(PartyProblem.NOT_ALLOWED), PartyRules.kick(this.party, this.member.id(), this.leader.id()));
        assertEquals(problem(PartyProblem.NOT_A_MEMBER), PartyRules.kick(this.party, this.leader.id(), this.stranger));
        assertEquals(problem(PartyProblem.SELF), PartyRules.kick(this.party, this.leader.id(), this.leader.id()));
    }

    @Test
    void onlyTheLeaderChangesRoles() {
        UUID lea = this.leader.id();
        assertEquals(FINE, PartyRules.promote(this.party, lea, this.member.id()));
        assertEquals(problem(PartyProblem.ALREADY_CO_LEADER), PartyRules.promote(this.party, lea, this.coLeader.id()));
        assertEquals(FINE, PartyRules.demote(this.party, lea, this.coLeader.id()));
        assertEquals(problem(PartyProblem.NOT_CO_LEADER), PartyRules.demote(this.party, lea, this.member.id()));
        assertEquals(FINE, PartyRules.transfer(this.party, lea, this.member.id()));
        assertEquals(problem(PartyProblem.SELF), PartyRules.transfer(this.party, lea, lea));
        assertEquals(
                problem(PartyProblem.ONLY_LEADER),
                PartyRules.promote(this.party, this.coLeader.id(), this.member.id()));
    }

    @Test
    void leadersChangeSettings() {
        assertEquals(FINE, PartyRules.changeSettings(this.party, this.coLeader.id()));
        assertEquals(problem(PartyProblem.NOT_ALLOWED), PartyRules.changeSettings(this.party, this.member.id()));
    }

    @Test
    void theOldestCoLeaderFollowsTheLeader() {
        PartyMember second = member("Cleo", PartyRole.CO_LEADER);
        assertEquals(this.coLeader, PartyRules.successor(List.of(this.member, this.coLeader, second)));
        assertEquals(this.member, PartyRules.successor(List.of(this.member, member("Max", PartyRole.MEMBER))));
    }

    @Test
    void oneAloneIsNoParty() {
        assertTrue(PartyRules.isOver(0, 3));
        assertTrue(PartyRules.isOver(1, 0));
        assertFalse(PartyRules.isOver(1, 1));
        assertFalse(PartyRules.isOver(2, 0));
    }
    // endregion

    @Test
    void missionsAreForAllUnlessItIsOff() {
        assertTrue(this.party.mayAcceptMissions(this.member.id()));
        assertFalse(this.party.mayAcceptMissions(this.stranger));
        Set<PartySetting> settings = PartySetting.with(this.party.settings(), PartySetting.MISSIONS, false);
        Party strict = new Party(this.party.id(), this.party.members(), settings);
        assertFalse(strict.mayAcceptMissions(this.member.id()));
        assertTrue(strict.mayAcceptMissions(this.coLeader.id()));
    }

    @Test
    void settingsSurviveTheDatabase() {
        assertEquals(Set.of(PartySetting.MISSIONS, PartySetting.TOGETHER), PartySetting.standard());
        assertEquals(PartySetting.standard(), PartySetting.fromText(PartySetting.toText(PartySetting.standard())));
        assertEquals(Set.of(), PartySetting.fromText(PartySetting.toText(Set.of())));
        assertEquals(Set.of(PartySetting.DAMAGE), PartySetting.fromText("DAMAGE,FROM_THE_FUTURE"));
        assertEquals(PartyRole.MEMBER, PartyRole.parse("FROM_THE_FUTURE"));
    }

    @Test
    void membersDriveTheVehiclesOfEachOtherUnlessTheyAreOnlyPassengers() {
        PartyMember one = this.party.members().getFirst();
        PartyMember other = this.party.members().getLast();
        assertTrue(this.party.mayDrive(one.id(), other.id()));
        assertFalse(this.party.mayDrive(UUID.randomUUID(), other.id()));
        Party passengers = new Party(
                this.party.id(),
                this.party.members(),
                PartySetting.with(this.party.settings(), PartySetting.PASSENGERS, true));
        assertFalse(passengers.mayDrive(one.id(), other.id()));
        assertTrue(passengers.mayDrive(one.id(), one.id()));
    }
}
