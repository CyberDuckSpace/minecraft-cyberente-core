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
package de.datenente.cyberente.preferences;

import de.datenente.cyberente.hibernate.DataOf;
import de.datenente.cyberente.hibernate.Scoped;
import de.datenente.cyberente.hibernate.SharedColumns;
import de.datenente.cyberente.serverdata.DataKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/** What a player chose for one {@link Setting}. Only describes the table, {@link SettingTable} works on it with SQL. */
@DataOf(DataKind.SETTINGS)
@Entity
@Table(name = "player_settings")
@IdClass(SQLPlayerSetting.Key.class)
public class SQLPlayerSetting implements Scoped {

    @Id
    @Column(length = Scoped.LENGTH)
    String scope;

    @Id
    @Column(columnDefinition = SharedColumns.UUID)
    String playerUuid;

    @Id
    @Column(columnDefinition = "varchar(" + Setting.MAX_ID + ") character set ascii collate ascii_bin")
    String setting;

    /** Null if the player took his choice back. */
    @Column(columnDefinition = "text")
    String choice;

    /** {@link SavedChoice#changedAt}: not by the clock of the database, which may be away when a player chooses. */
    @Column(nullable = false)
    long changedAt;

    /** The primary key. */
    public static class Key implements Serializable {

        String scope;
        String playerUuid;
        String setting;

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key
                    && Objects.equals(this.scope, key.scope)
                    && Objects.equals(this.playerUuid, key.playerUuid)
                    && Objects.equals(this.setting, key.setting);
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.scope, this.playerUuid, this.setting);
        }
    }
}
