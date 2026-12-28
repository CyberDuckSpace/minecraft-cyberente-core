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

/** What came out of something a player wanted. */
public enum FriendAnswer {
    // It worked
    REQUESTED(true, "friend.answer.requested"),
    /** They are friends now, also if both have asked. */
    FRIENDS(true, "friend.answer.friends"),
    DENIED(true, "friend.answer.denied"),
    WITHDRAWN(true, "friend.answer.withdrawn"),
    REMOVED(true, "friend.answer.removed"),
    // Nothing has changed
    SELF(false, "friend.answer.self"),
    ALREADY_FRIENDS(false, "friend.answer.already-friends"),
    ALREADY_REQUESTED(false, "friend.answer.already-requested"),
    /** The other one said no a short time ago. */
    DENIED_BEFORE(false, "friend.answer.denied-before"),
    /** The player took his request back a moment ago. */
    TOO_FAST(false, "friend.answer.too-fast"),
    /** The other one wants no requests. */
    NOT_WANTED(false, "friend.answer.not-wanted"),
    FULL(false, "friend.answer.full"),
    OTHER_FULL(false, "friend.answer.other-full"),
    TOO_MANY_REQUESTS(false, "friend.answer.too-many-requests"),
    NO_REQUEST(false, "friend.answer.no-request"),
    NOT_FRIENDS(false, "friend.answer.not-friends");

    private final boolean worked;
    private final String messageKey;

    FriendAnswer(boolean worked, String messageKey) {
        this.worked = worked;
        this.messageKey = messageKey;
    }

    public boolean worked() {
        return this.worked;
    }

    /** {@code {0}} is the name of the other player. */
    String messageKey() {
        return this.messageKey;
    }
}
