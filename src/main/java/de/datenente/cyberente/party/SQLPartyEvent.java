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
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** What happened in a party, for all servers; kept for some minutes. Only describes the table, see {@link SQLParty}. */
@DataOf(value = DataKind.PARTY, copy = false)
@Entity
@Table(name = "party_events")
public class SQLPartyEvent implements Scoped {

    /** {@link Scoped}: server or group the party belongs to (ADR-074). */
    @Column(nullable = false, length = Scoped.LENGTH)
    String scope;

    private static final String TEXT_COLUMN = "varchar(512) character set utf8mb4";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, columnDefinition = SharedColumns.UUID)
    String partyId;

    /** Name of a {@link PartyEventKind}; servers ignore names they do not know. */
    @Column(nullable = false, length = 32)
    String kind;

    @Column(columnDefinition = SharedColumns.UUID)
    String actorUuid;

    @Column(length = SharedColumns.NAME_LENGTH)
    String actorName;

    @Column(columnDefinition = SharedColumns.UUID)
    String targetUuid;

    @Column(length = SharedColumns.NAME_LENGTH)
    String targetName;

    @Column(nullable = false, columnDefinition = TEXT_COLUMN)
    String text;

    @Column(nullable = false, columnDefinition = SharedColumns.TIME)
    LocalDateTime created;
}
