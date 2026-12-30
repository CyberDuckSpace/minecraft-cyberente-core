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
package de.datenente.cyberente.hibernate.mappings;

import de.datenente.cyberente.hibernate.DataOf;
import de.datenente.cyberente.hibernate.Scoped;
import de.datenente.cyberente.serverdata.DataKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Playtime and deaths of a player on one server or group (ADR-074); {@link SQLPlayer} stays the register of names. Only
 * for the layout of the table, {@code PlayerDatabase} writes it with single statements.
 */
@Getter
@NoArgsConstructor
@DataOf(DataKind.STATS)
@Entity
@Table(name = "player_stats")
@IdClass(SQLPlayerStats.Key.class)
public class SQLPlayerStats implements Scoped {

    @Id
    @Column(length = Scoped.LENGTH)
    private String scope;

    @Id
    @Column(columnDefinition = "varchar(36) character set ascii collate ascii_bin")
    private String playerUuid;

    /** Minutes. */
    @Column(nullable = false)
    private long playtime;

    @Column(nullable = false)
    private long deaths;

    /** Both columns together. */
    public record Key(String scope, String playerUuid) implements Serializable {}
}
