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

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** All parties of all servers in memory, as last read from the database. Read from any thread. */
final class PartyBook {

    private record Pages(Map<UUID, PartyState> parties, Map<UUID, UUID> partyOfPlayer) {}

    private volatile Pages pages = new Pages(Map.of(), Map.of());

    // region Read
    Optional<Party> party(UUID id) {
        return Optional.ofNullable(this.pages.parties().get(id)).map(PartyState::party);
    }

    Optional<Party> of(UUID player) {
        Pages current = this.pages;
        return Optional.ofNullable(current.partyOfPlayer().get(player))
                .map(id -> current.parties().get(id).party());
    }

    /** Open invitations of a player, the newest first. */
    List<PartyInvite> invitesFor(UUID player) {
        long now = System.nanoTime();
        return this.pages.parties().values().stream()
                .flatMap(state -> state.invite(player).stream())
                .filter(invite -> invite.isOpen(now))
                .sorted(Comparator.comparingLong((PartyInvite invite) -> invite.expiresAt() - now)
                        .reversed())
                .toList();
    }

    /** Everybody who is in a party. */
    Set<UUID> players() {
        return this.pages.partyOfPlayer().keySet();
    }
    // endregion

    // region Write, one thread at a time
    /** Replaces everything. */
    synchronized Map<UUID, PartyChange> replaceAll(Collection<PartyState> current) {
        Set<UUID> ids = new HashSet<>(this.pages.parties().keySet());
        current.forEach(state -> ids.add(state.party().id()));
        return replace(ids, current);
    }

    /**
     * Replaces some parties.
     *
     * @param ids those that were read again
     * @param current those of them that still exist
     */
    synchronized Map<UUID, PartyChange> replace(Set<UUID> ids, Collection<PartyState> current) {
        Map<UUID, PartyState> old = this.pages.parties();
        Map<UUID, PartyState> parties = new HashMap<>(old);
        parties.keySet().removeAll(ids);
        current.forEach(state -> parties.put(state.party().id(), state));
        Map<UUID, UUID> partyOfPlayer = new HashMap<>();
        parties.forEach((id, state) -> state.party().members().forEach(member -> partyOfPlayer.put(member.id(), id)));
        this.pages = new Pages(Map.copyOf(parties), Map.copyOf(partyOfPlayer));

        Map<UUID, PartyChange> changes = new HashMap<>();
        for (UUID id : ids) {
            PartyState before = old.get(id);
            PartyState after = parties.get(id);
            if (before == null && after == null) continue;
            changes.put(
                    id, new PartyChange(before == null ? null : before.party(), after == null ? null : after.party()));
        }
        return changes;
    }
    // endregion
}
