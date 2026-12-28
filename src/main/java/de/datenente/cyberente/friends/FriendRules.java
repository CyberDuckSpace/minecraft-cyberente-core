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

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Who may ask whom. Only looks, changes nothing. */
final class FriendRules {

    static final int MAX_FRIENDS = 100;

    /** Requests of one player nobody has answered. */
    static final int MAX_REQUESTS = 30;

    /** A request nobody answers is forgotten. */
    static final Duration REQUEST_TIME = Duration.ofDays(30);

    /** After a no. */
    static final Duration DENIED_TIME = Duration.ofDays(1);

    /** After taking a request back. */
    static final Duration WITHDRAWN_TIME = Duration.ofMinutes(1);

    /**
     * What counts about one of the two players.
     *
     * @param requests he waits for an answer to
     */
    record Side(boolean wantsRequests, int friends, int requests) {}

    private FriendRules() {}

    /**
     * What happens when {@code actor} asks {@code target}.
     *
     * @param relation what is between them already
     * @param age how long it is like that
     */
    static FriendAnswer add(UUID actor, UUID target, Side own, Side other, @Nullable Relation relation, Duration age) {
        if (actor.equals(target)) return FriendAnswer.SELF;
        if (relation != null) {
            if (relation.isRequestTo(actor)) return accept(own, other);
            Optional<FriendAnswer> problem = problem(actor, relation, age);
            if (problem.isPresent()) return problem.get();
        }
        if (!other.wantsRequests()) return FriendAnswer.NOT_WANTED;
        if (own.friends() >= MAX_FRIENDS) return FriendAnswer.FULL;
        if (own.requests() >= MAX_REQUESTS) return FriendAnswer.TOO_MANY_REQUESTS;
        return FriendAnswer.REQUESTED;
    }

    private static Optional<FriendAnswer> problem(UUID actor, Relation relation, Duration age) {
        boolean askedBefore = relation.requester().equals(actor);
        return switch (relation.state()) {
            case FRIENDS -> Optional.of(FriendAnswer.ALREADY_FRIENDS);
            case REQUESTED -> Optional.of(FriendAnswer.ALREADY_REQUESTED);
            case DENIED ->
                askedBefore && age.compareTo(DENIED_TIME) < 0
                        ? Optional.of(FriendAnswer.DENIED_BEFORE)
                        : Optional.empty();
            case WITHDRAWN ->
                askedBefore && age.compareTo(WITHDRAWN_TIME) < 0
                        ? Optional.of(FriendAnswer.TOO_FAST)
                        : Optional.empty();
        };
    }

    static FriendAnswer accept(Side own, Side other) {
        if (own.friends() >= MAX_FRIENDS) return FriendAnswer.FULL;
        if (other.friends() >= MAX_FRIENDS) return FriendAnswer.OTHER_FULL;
        return FriendAnswer.FRIENDS;
    }
}
