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
package de.datenente.cyberente.whitelist;

import de.datenente.cyberente.hibernate.SharedColumns;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/**
 * A player on a whitelist. Whoever is removed keeps his row, it only becomes inactive: so nobody comes back when a server
 * adds the list of Minecraft later. See {@link SQLWhitelist}.
 */
@Entity
@Table(
        name = "whitelist_entries",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "whitelist_entries_player",
                        columnNames = {"listName", "playerUuid"}))
public class SQLWhitelistEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, length = SQLWhitelist.LIST_LENGTH)
    String listName;

    /** What counts. */
    @Column(nullable = false, columnDefinition = SharedColumns.UUID)
    String playerUuid;

    /** Only for people, that of the last join. */
    @Column(nullable = false, columnDefinition = SQLWhitelist.NAME_COLUMN)
    String name;

    @Column(nullable = false)
    boolean active;

    /** Name of an {@link EntrySource}; other programs may use their own. */
    @Column(nullable = false, length = 16)
    String source;

    @Column(nullable = false, columnDefinition = SharedColumns.TIME)
    LocalDateTime added;

    /** Null for the console and for {@link EntrySource#MINECRAFT}. */
    @Column(columnDefinition = SharedColumns.UUID)
    String addedByUuid;

    @Column(nullable = false, columnDefinition = SQLWhitelist.NAME_COLUMN)
    String addedByName;

    /** This and the next two are null while the entry is active. */
    @Column(columnDefinition = SharedColumns.TIME)
    LocalDateTime removed;

    @Column(columnDefinition = SharedColumns.UUID)
    String removedByUuid;

    @Column(columnDefinition = SQLWhitelist.NAME_COLUMN)
    String removedByName;
}
