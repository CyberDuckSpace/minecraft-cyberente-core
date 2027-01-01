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
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.serverdata.DataKind;
import de.datenente.cyberente.utils.hibernate.TimestampEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

/** Copy of what a player carries and of the ender chest. The player's own data file stays the original. */
@NoArgsConstructor
@Getter
@Setter
@DataOf(value = DataKind.INVENTORIES, copy = false)
@Entity
@Table(
        name = "inventory_copies",
        uniqueConstraints = {
            @UniqueConstraint(
                    name = "uk_inventory_copies_scope_player",
                    columnNames = {"scope", "playerUuid"})
        })
@NamedQuery(
        name = SQLInventoryCopy.HQL_GET_BY_PLAYER_UUID,
        query = "FROM SQLInventoryCopy copy WHERE copy.scope = :scope AND copy.playerUuid = :playerUuid")
public class SQLInventoryCopy extends TimestampEntity implements Scoped {

    public static final String HQL_GET_BY_PLAYER_UUID = "@HQL_GET_SQLINVENTORYCOPY_BY_PLAYER_UUID";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, length = Scoped.LENGTH)
    String scope;

    @Column(nullable = false, length = 36)
    String playerUuid;

    /** World group of the carried items. */
    @Column(nullable = false, columnDefinition = "varchar(255) character set utf8mb4 collate utf8mb4_bin")
    String groupName;

    /** Items as text, see {@code NbtInventory}. */
    @Column(nullable = false, columnDefinition = "mediumtext")
    String contents;

    /** Items as text, see {@code NbtInventory}. */
    @Column(nullable = false, columnDefinition = "mediumtext")
    String enderChest;

    /** Whose ender chest it is, see {@link PlayMode#stored()}. */
    @Column(length = PlayMode.ID_LENGTH)
    @Nullable String enderChestMode;

    /** When the copy was made, in milliseconds. */
    @Column(nullable = false)
    long copiedAt;
}
