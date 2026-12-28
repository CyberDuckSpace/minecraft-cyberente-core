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

import java.util.UUID;

/**
 * A friendship or a request; one for both directions.
 *
 * @param requester who asked
 * @param changed microseconds since 1970 by the clock of the database, for the order
 */
record Relation(Pair pair, RelationState state, UUID requester, long changed) {

    boolean isFriendship() {
        return this.state == RelationState.FRIENDS;
    }

    /** Whether the player still has to answer it. */
    boolean isRequestTo(UUID player) {
        return this.state == RelationState.REQUESTED && !this.requester.equals(player);
    }

    /** Whether the player waits for an answer. */
    boolean isRequestOf(UUID player) {
        return this.state == RelationState.REQUESTED && this.requester.equals(player);
    }
}
