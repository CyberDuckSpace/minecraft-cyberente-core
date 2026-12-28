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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PartyBookTest {

    private final PartyMember lea = PartyRulesTest.member("Lea", PartyRole.LEADER);
    private final PartyMember mia = PartyRulesTest.member("Mia", PartyRole.MEMBER);
    private final PartyMember max = PartyRulesTest.member("Max", PartyRole.MEMBER);
    private final PartyBook book = new PartyBook();
    private Party party;

    /** Writes down what it hears. */
    private final List<String> heard = new ArrayList<>();

    private final PartyListener listener = new PartyListener() {
        @Override
        public void joined(Party party, PartyMember member) {
            PartyBookTest.this.heard.add("joined " + member.name() + " of " + names(party));
        }

        @Override
        public void left(Party party, PartyMember member) {
            PartyBookTest.this.heard.add("left " + member.name() + " of " + names(party));
        }

        @Override
        public void dissolved(Party party) {
            PartyBookTest.this.heard.add("dissolved " + names(party));
        }
    };

    private static String names(Party party) {
        return String.join(",", party.members().stream().map(PartyMember::name).toList());
    }

    @BeforeEach
    void start() {
        this.party = PartyRulesTest.party(this.lea, this.mia);
        this.book.replaceAll(List.of(state(this.party)));
    }

    private static PartyState state(Party party) {
        return new PartyState(party, List.of());
    }

    private Party with(PartyMember... members) {
        return new Party(this.party.id(), List.of(members), this.party.settings());
    }

    private void change(Set<UUID> gone, PartyState... now) {
        this.book.replace(Set.of(this.party.id()), List.of(now)).values().forEach(change -> {
            change.tell(this.listener, gone);
        });
    }

    @Test
    void findsThePartyOfAPlayer() {
        assertEquals(Optional.of(this.party), this.book.of(this.mia.id()));
        assertEquals(Optional.empty(), this.book.of(this.max.id()));
        assertEquals(Set.of(this.lea.id(), this.mia.id()), this.book.players());
    }

    @Test
    void tellsWhoJoins() {
        change(Set.of(), state(with(this.lea, this.mia, this.max)));
        assertEquals(List.of("joined Max of Lea,Mia,Max"), this.heard);
        assertTrue(this.book.of(this.max.id()).isPresent());
    }

    @Test
    void tellsWhoLeaves() {
        change(Set.of(), state(with(this.lea, this.mia, this.max)));
        this.heard.clear();
        change(Set.of(this.mia.id()), state(with(this.lea, this.max)));
        assertEquals(List.of("left Mia of Lea,Max"), this.heard);
        assertEquals(Optional.empty(), this.book.of(this.mia.id()));
    }

    @Test
    void tellsWhoLeftBeforeTheEnd() {
        change(Set.of(this.lea.id()));
        assertEquals(List.of("left Lea of Mia", "dissolved Mia"), this.heard);
        assertEquals(Set.of(), this.book.players());
    }

    @Test
    void aChangeWithoutEventsEndsForAll() {
        Map<UUID, PartyChange> changes = this.book.replaceAll(List.of());
        changes.values().forEach(change -> change.tell(this.listener, Set.of()));
        assertEquals(List.of("dissolved Lea,Mia"), this.heard);
    }

    @Test
    void aSettingIsNoNewsForListeners() {
        change(Set.of(), state(new Party(this.party.id(), this.party.members(), Set.of())));
        assertEquals(List.of(), this.heard);
        assertFalse(this.book.of(this.lea.id()).orElseThrow().has(PartySetting.TOGETHER));
    }

    @Test
    void protectsMembersUnlessDamageIsOn() {
        PartyProtection protection = new PartyProtection(this.book);
        assertTrue(protection.protects(this.lea.id(), this.mia.id()));
        assertFalse(protection.protects(this.lea.id(), this.lea.id()));
        assertFalse(protection.protects(this.max.id(), this.mia.id()));
        assertFalse(protection.protects(this.lea.id(), this.max.id()));
        Party rough = new Party(this.party.id(), this.party.members(), Set.of(PartySetting.DAMAGE));
        change(Set.of(), state(rough));
        assertFalse(protection.protects(this.lea.id(), this.mia.id()));
    }

    @Test
    void theNewestInvitationComesFirst() {
        long now = System.nanoTime();
        Person ina = new Person(this.max.id(), "Max");
        Party other = PartyRulesTest.party(PartyRulesTest.member("Olga", PartyRole.LEADER));
        PartyInvite old = new PartyInvite(this.party.id(), ina, this.lea.person(), false, now + 20_000_000_000L);
        PartyInvite fresh = new PartyInvite(other.id(), ina, other.leader().person(), false, now + 50_000_000_000L);
        this.book.replaceAll(List.of(new PartyState(this.party, List.of(old)), new PartyState(other, List.of(fresh))));
        assertEquals(List.of(fresh, old), this.book.invitesFor(this.max.id()));
        assertEquals(List.of(), this.book.invitesFor(this.mia.id()));
    }
}
