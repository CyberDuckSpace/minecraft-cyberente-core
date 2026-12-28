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

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** A party. Only describes the table, {@link PartyTables} reads and writes it; its row is the lock for all changes. */
@Entity
@Table(name = "party_parties")
public class SQLParty {

    /** Binary: compared exactly, not like text. */
    static final String UUID_COLUMN = "varchar(36) character set ascii collate ascii_bin";

    static final String TIME_COLUMN = "datetime(3)";

    static final String TEXT_COLUMN = "varchar(512) character set utf8mb4";

    static final int NAME_LENGTH = 64;

    @Id
    @Column(columnDefinition = UUID_COLUMN)
    String id;

    /** Names of every {@link PartySetting} that is on. */
    @Column(nullable = false)
    String settings;

    @Column(nullable = false, columnDefinition = TIME_COLUMN)
    LocalDateTime created;
}
