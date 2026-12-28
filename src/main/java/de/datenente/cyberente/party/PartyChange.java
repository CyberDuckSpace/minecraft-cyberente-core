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

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A party before and after this server read it again; null if it did not exist. */
record PartyChange(@Nullable Party before, @Nullable Party after) {

    /** @param gone who left according to the events; needed if the party is gone too */
    void tell(PartyListener listener, Set<UUID> gone) {
        if (this.before != null) tellLosses(listener, gone);
        if (this.after == null) return;
        for (PartyMember member : this.after.members()) {
            if (this.before == null || !this.before.contains(member.id())) listener.joined(this.after, member);
        }
    }

    private void tellLosses(PartyListener listener, Set<UUID> gone) {
        Party rest = this.before;
        for (PartyMember member : this.before.members()) {
            boolean stays = this.after == null ? !gone.contains(member.id()) : this.after.contains(member.id());
            if (stays) continue;
            rest = this.after == null ? rest.without(member.id()) : this.after;
            listener.left(rest, member);
        }
        if (this.after == null) listener.dissolved(rest);
    }

    /** Everybody who was or is in it. */
    Set<UUID> players() {
        Set<UUID> players = new HashSet<>();
        if (this.before != null) this.before.members().forEach(member -> players.add(member.id()));
        if (this.after != null) this.after.members().forEach(member -> players.add(member.id()));
        return players;
    }
}
