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

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A party at one moment; it never changes, ask {@link Parties} again for the current one.
 *
 * @param members at least one, who joined first comes first
 * @param settings everything that is on
 */
public record Party(UUID id, List<PartyMember> members, Set<PartySetting> settings) {

    public Party {
        members = List.copyOf(members);
        settings = Set.copyOf(settings);
    }

    public PartyMember leader() {
        return this.members.stream()
                .filter(member -> member.role() == PartyRole.LEADER)
                .findFirst()
                .orElseGet(this.members::getFirst);
    }

    public boolean isLeader(UUID player) {
        return leader().id().equals(player);
    }

    public Optional<PartyMember> member(UUID player) {
        return this.members.stream()
                .filter(member -> member.id().equals(player))
                .findFirst();
    }

    /** By name, ignoring case. */
    public Optional<PartyMember> member(String name) {
        return this.members.stream()
                .filter(member -> member.name().equalsIgnoreCase(name))
                .findFirst();
    }

    public boolean contains(UUID player) {
        return member(player).isPresent();
    }

    /** Whether the setting is on. */
    public boolean has(PartySetting setting) {
        return this.settings.contains(setting);
    }

    /** Leader or co-leader. */
    public boolean leads(UUID player) {
        return member(player).filter(member -> member.role().leads()).isPresent();
    }

    /** Whether this member may accept a mission for everybody. */
    public boolean mayAcceptMissions(UUID player) {
        return leads(player) || (contains(player) && has(PartySetting.MISSIONS));
    }

    /** Whether this member may drive and open the vehicles of the owner; everybody else in the party may ride. */
    public boolean mayDrive(UUID player, UUID owner) {
        return contains(player) && contains(owner) && (player.equals(owner) || !has(PartySetting.PASSENGERS));
    }

    /** Without this member; only while others are left. */
    Party without(UUID player) {
        return new Party(
                this.id,
                this.members.stream()
                        .filter(member -> !member.id().equals(player))
                        .toList(),
                this.settings);
    }
}
