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

import de.datenente.cyberente.hibernate.DataOf;
import de.datenente.cyberente.hibernate.Scoped;
import de.datenente.cyberente.hibernate.SharedColumns;
import de.datenente.cyberente.serverdata.DataKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/** A player in a party; the key makes sure that nobody is in two. Only describes the table, see {@link SQLParty}. */
@DataOf(value = DataKind.PARTY, copy = false)
@Entity
@Table(name = "party_members", indexes = @Index(name = "party_members_party", columnList = "partyId"))
@IdClass(SQLPartyMember.Key.class)
public class SQLPartyMember implements Scoped {

    /** {@link Scoped}: a player is in one party per server or group (ADR-074). */
    @Id
    @Column(length = Scoped.LENGTH)
    String scope;

    @Id
    @Column(columnDefinition = SharedColumns.UUID)
    String playerUuid;

    @Column(nullable = false, columnDefinition = SharedColumns.UUID)
    String partyId;

    @Column(nullable = false, length = SharedColumns.NAME_LENGTH)
    String name;

    /** Name of a {@link PartyRole}. */
    @Column(nullable = false, length = 16)
    String role;

    @Column(nullable = false)
    boolean follows;

    @Column(nullable = false, columnDefinition = SharedColumns.TIME)
    LocalDateTime joined;

    /** Last time the player was on any server. */
    @Column(nullable = false, columnDefinition = SharedColumns.TIME)
    LocalDateTime lastSeen;

    /** The primary key. */
    public static class Key implements Serializable {
        String scope;
        String playerUuid;

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key
                    && Objects.equals(this.scope, key.scope)
                    && Objects.equals(this.playerUuid, key.playerUuid);
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.scope, this.playerUuid);
        }
    }
}
