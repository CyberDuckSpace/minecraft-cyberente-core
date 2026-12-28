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

/** Why something does not work. */
public enum PartyProblem {
    NO_PARTY("party.problem.no-party"),
    NOT_ALLOWED("party.problem.not-allowed"),
    ONLY_LEADER("party.problem.only-leader"),
    SELF("party.problem.self"),
    NOT_A_MEMBER("party.problem.not-a-member"),
    ALREADY_A_MEMBER("party.problem.already-a-member"),
    IN_ANOTHER_PARTY("party.problem.in-another-party"),
    ALREADY_INVITED("party.problem.already-invited"),
    FULL("party.problem.full"),
    NO_INVITE("party.problem.no-invite"),
    /** The one who wants to accept is in a party. */
    LEAVE_FIRST("party.problem.leave-first"),
    ALREADY_CO_LEADER("party.problem.already-co-leader"),
    NOT_CO_LEADER("party.problem.not-co-leader");

    private final String messageKey;

    PartyProblem(String messageKey) {
        this.messageKey = messageKey;
    }

    /** {@code {0}} is the name of the other player. */
    String messageKey() {
        return this.messageKey;
    }
}
