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

/**
 * Hears about changes of all parties, also those made on another server; every server tells it once. Called one after
 * the other on the global region, {@link Parties} already has the new state. Players are on their own threads: use the
 * scheduler of the player for everything else than messages.
 *
 * <p>What happened while this server was off is not told: compare with {@link Parties#of} when a player joins the server.
 */
public interface PartyListener {

    /** Also for the first player of a new party. */
    default void joined(Party party, PartyMember member) {}

    /**
     * The player has left, was kicked or was offline for too long.
     *
     * @param party without the player; it has nobody left if {@link #dissolved} follows and nobody remained
     */
    default void left(Party party, PartyMember member) {}

    /**
     * The party does not exist anymore; {@link #left} was already told for those who left before.
     *
     * @param party with everybody who was still in it, usually one player
     */
    default void dissolved(Party party) {}
}
