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

import java.util.Arrays;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * What the servers tell each other in {@code party_events}. In the texts {@code {0}} is who did it, {@code {1}} whom it
 * is about and {@code {2}} the text of the event.
 */
enum PartyEventKind {
    INVITED("party.event.invited", "party.event.invited-you"),
    DENIED("party.event.denied", "party.event.denied-you"),
    EXPIRED("party.event.expired", "party.event.expired-you"),
    JOINED("party.event.joined", "party.event.joined-you"),
    LEFT("party.event.left", "party.event.left-you"),
    KICKED("party.event.kicked", "party.event.kicked-you"),
    /** Was offline for too long. */
    TIMED_OUT("party.event.timed-out", null),
    PROMOTED("party.event.promoted", "party.event.promoted-you"),
    DEMOTED("party.event.demoted", "party.event.demoted-you"),
    LEADER("party.event.leader", "party.event.leader-you"),
    DISSOLVED("party.event.dissolved", null),
    /** The text is the name of a {@link PartySetting}. */
    SETTING_ON("party.event.setting-on", null),
    SETTING_OFF("party.event.setting-off", null),
    /** Somebody follows the leader or not anymore; nobody is told. */
    FOLLOW(null, null),
    /** The text is what the player wrote. */
    CHAT("party.event.chat", null),
    /** The leader goes to the server in the text and comes from the server with the name of the target. */
    SWITCH("party.event.switch", null);

    private final @Nullable String forAll;
    private final @Nullable String forTarget;

    PartyEventKind(@Nullable String forAll, @Nullable String forTarget) {
        this.forAll = forAll;
        this.forTarget = forTarget;
    }

    /** What all members read; null if they are not told. */
    @Nullable String forAll() {
        return this.forAll;
    }

    /** What the player reads whom it is about; null if it is the same. */
    @Nullable String forTarget() {
        return this.forTarget;
    }

    /** Whether the party has to be read again. */
    boolean changesParty() {
        return this != CHAT && this != SWITCH;
    }

    /** Whether the target is not a member anymore. */
    boolean isGone() {
        return this == LEFT || this == KICKED || this == TIMED_OUT;
    }

    /** Empty for one of a newer version. */
    static Optional<PartyEventKind> parse(String name) {
        return Arrays.stream(values()).filter(kind -> kind.name().equals(name)).findFirst();
    }
}
