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
package de.datenente.cyberente.friends;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.network.Person;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FriendBookTest {

    private static final Person LEA = new Person(UUID.randomUUID(), "Lea");
    private static final Person MIA = new Person(UUID.randomUUID(), "Mia");
    private static final Person TOM = new Person(UUID.randomUUID(), "Tom");
    private static final Relation FRIENDS = relation(LEA, MIA, RelationState.FRIENDS, 1);
    private static final Relation REQUEST = relation(TOM, LEA, RelationState.REQUESTED, 2);

    private final FriendBook book = new FriendBook();

    private static Relation relation(Person requester, Person other, RelationState state, long changed) {
        return new Relation(Pair.of(requester.id(), other.id()), state, requester.id(), changed);
    }

    private static FriendPlayer player(Person person, long named, Set<FriendSetting> off) {
        return new FriendPlayer(person.id(), person.name(), named, off);
    }

    @BeforeEach
    void start() {
        this.book.put(List.of(player(LEA, 1, Set.of()), player(MIA, 1, Set.of()), player(TOM, 1, Set.of())));
        this.book.replaceAll(List.of(FRIENDS, REQUEST));
    }

    @Test
    void isTheSameInBothDirections() {
        assertTrue(this.book.areFriends(LEA.id(), MIA.id()) && this.book.areFriends(MIA.id(), LEA.id()));
        assertEquals(List.of(MIA), this.book.friendsOf(LEA.id()));
        assertEquals(List.of(LEA), this.book.friendsOf(MIA.id()));
        assertFalse(this.book.areFriends(LEA.id(), TOM.id()));
        assertEquals(List.of(TOM), this.book.requestsTo(LEA.id()));
        assertEquals(List.of(LEA), this.book.requestsOf(TOM.id()));
        assertTrue(this.book.requestsTo(TOM.id()).isEmpty());
    }

    @Test
    void knowsWhatCameLater() {
        assertEquals(List.of(TOM), this.book.requestsTo(LEA.id(), 1));
        assertTrue(this.book.requestsTo(LEA.id(), 2).isEmpty());
    }

    @Test
    void tellsOnlyWhatChanged() {
        assertTrue(this.book.replaceAll(List.of(FRIENDS, REQUEST)).isEmpty());
        List<RelationChange> removed = this.book.replace(Set.of(FRIENDS.pair()), List.of());
        assertTrue(removed.size() == 1 && removed.getFirst().isEndOfFriendship());
        assertTrue(this.book.friendsOf(MIA.id()).isEmpty());
        assertEquals(List.of(TOM), this.book.requestsTo(LEA.id()));
        Relation accepted = relation(TOM, LEA, RelationState.FRIENDS, 3);
        List<RelationChange> added = this.book.replace(Set.of(REQUEST.pair()), List.of(accepted));
        assertTrue(added.size() == 1 && added.getFirst().isNewFriendship());
    }

    @Test
    void aNameBelongsToWhoGotItLast() {
        Person newLea = new Person(UUID.randomUUID(), "lea");
        this.book.put(List.of(player(newLea, 5, Set.of())));
        assertEquals(newLea, this.book.find("LEA").orElseThrow());
        assertTrue(this.book.find("Max").isEmpty());
    }

    @Test
    void settingsAreOnUntilTheyAreOff() {
        assertTrue(this.book.has(UUID.randomUUID(), FriendSetting.JUMP));
        Set<FriendSetting> off = EnumSet.of(FriendSetting.JUMP, FriendSetting.NOTIFY);
        assertEquals(off, FriendSetting.fromText(FriendSetting.toText(off)));
        assertTrue(FriendSetting.fromText("").isEmpty());
        assertTrue(FriendSetting.fromText("FROM_THE_FUTURE").isEmpty());
        this.book.put(List.of(player(LEA, 1, off)));
        assertFalse(this.book.has(LEA.id(), FriendSetting.JUMP));
        assertTrue(this.book.has(LEA.id(), FriendSetting.ONLINE));
    }
}
