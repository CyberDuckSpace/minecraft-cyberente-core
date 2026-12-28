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

import de.datenente.cyberente.friends.FriendRules.Side;
import java.time.Duration;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class FriendRulesTest {

    private static final UUID LEA = UUID.randomUUID();
    private static final UUID MIA = UUID.randomUUID();
    private static final Side USUAL = new Side(true, 0, 0);
    private static final Side FULL = new Side(true, FriendRules.MAX_FRIENDS, 0);
    private static final Duration SHORT = Duration.ofSeconds(5);

    private static Relation relation(RelationState state, UUID requester) {
        return new Relation(Pair.of(LEA, MIA), state, requester, 0);
    }

    private static FriendAnswer leaAsks(@Nullable Relation relation, Duration age) {
        return FriendRules.add(LEA, MIA, USUAL, USUAL, relation, age);
    }

    @Test
    void asksOnce() {
        assertEquals(FriendAnswer.REQUESTED, leaAsks(null, SHORT));
        assertEquals(FriendAnswer.ALREADY_REQUESTED, leaAsks(relation(RelationState.REQUESTED, LEA), SHORT));
        assertEquals(FriendAnswer.ALREADY_FRIENDS, leaAsks(relation(RelationState.FRIENDS, MIA), SHORT));
        assertEquals(FriendAnswer.SELF, FriendRules.add(LEA, LEA, USUAL, USUAL, null, SHORT));
    }

    @Test
    void bothWhoAskAreFriends() {
        Relation miaAsked = relation(RelationState.REQUESTED, MIA);
        assertEquals(FriendAnswer.FRIENDS, leaAsks(miaAsked, SHORT));
        // Whoever has asked wants this one
        Side wantsNone = new Side(false, 0, 0);
        assertEquals(FriendAnswer.FRIENDS, FriendRules.add(LEA, MIA, USUAL, wantsNone, miaAsked, SHORT));
    }

    @Test
    void waitsAfterANo() {
        Relation denied = relation(RelationState.DENIED, LEA);
        assertEquals(FriendAnswer.DENIED_BEFORE, leaAsks(denied, SHORT));
        assertEquals(FriendAnswer.REQUESTED, leaAsks(denied, FriendRules.DENIED_TIME));
        assertEquals(FriendAnswer.REQUESTED, leaAsks(relation(RelationState.DENIED, MIA), SHORT));
        Relation withdrawn = relation(RelationState.WITHDRAWN, LEA);
        assertEquals(FriendAnswer.TOO_FAST, leaAsks(withdrawn, SHORT));
        assertEquals(FriendAnswer.REQUESTED, leaAsks(withdrawn, FriendRules.WITHDRAWN_TIME));
    }

    @Test
    void keepsTheLimits() {
        Side waiting = new Side(true, 0, FriendRules.MAX_REQUESTS);
        assertEquals(FriendAnswer.FULL, FriendRules.add(LEA, MIA, FULL, USUAL, null, SHORT));
        assertEquals(FriendAnswer.TOO_MANY_REQUESTS, FriendRules.add(LEA, MIA, waiting, USUAL, null, SHORT));
        assertEquals(FriendAnswer.NOT_WANTED, FriendRules.add(LEA, MIA, USUAL, new Side(false, 0, 0), null, SHORT));
        assertEquals(FriendAnswer.FULL, FriendRules.accept(FULL, USUAL));
        assertEquals(FriendAnswer.OTHER_FULL, FriendRules.accept(USUAL, FULL));
    }
}
