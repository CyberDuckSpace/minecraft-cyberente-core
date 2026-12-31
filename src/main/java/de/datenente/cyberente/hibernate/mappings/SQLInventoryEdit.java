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
import de.datenente.cyberente.inventories.EditState;
import de.datenente.cyberente.inventories.ItemContainer;
import de.datenente.cyberente.serverdata.DataKind;
import de.datenente.cyberente.utils.hibernate.TimestampEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

/** One changed slot from {@code /player}: the log, and for offline players the change that is still to be made. */
@NoArgsConstructor
@Getter
@Setter
@DataOf(value = DataKind.INVENTORIES, copy = false)
@Entity
@Table(
        name = "inventory_edits",
        indexes = {
            @Index(name = "ix_inventory_edits_scope_player_state", columnList = "scope, playerUuid, state"),
            @Index(name = "ux_inventory_edits_request", columnList = "request", unique = true)
        })
@NamedQuery(
        name = SQLInventoryEdit.HQL_GET_BY_PLAYER_AND_STATE,
        query = "FROM SQLInventoryEdit edit WHERE edit.scope = :scope AND edit.playerUuid = :playerUuid"
                + " AND edit.state = :state"
                + " ORDER BY edit.id")
@NamedQuery(
        name = SQLInventoryEdit.HQL_COUNT_BY_REQUEST,
        query = "SELECT count(edit) FROM SQLInventoryEdit edit WHERE edit.request = :request")
@NamedQuery(
        name = SQLInventoryEdit.HQL_GET_NEWEST_BY_PLAYER,
        query = "FROM SQLInventoryEdit edit WHERE edit.scope = :scope AND edit.playerUuid = :playerUuid"
                + " ORDER BY edit.id DESC")
public class SQLInventoryEdit extends TimestampEntity implements Scoped {

    public static final String HQL_GET_BY_PLAYER_AND_STATE = "@HQL_GET_SQLINVENTORYEDIT_BY_PLAYER_AND_STATE";
    public static final String HQL_GET_NEWEST_BY_PLAYER = "@HQL_GET_SQLINVENTORYEDIT_NEWEST_BY_PLAYER";
    public static final String HQL_COUNT_BY_REQUEST = "@HQL_COUNT_SQLINVENTORYEDIT_BY_REQUEST";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, length = Scoped.LENGTH)
    String scope;

    @Column(nullable = false, length = 36)
    String playerUuid;

    /** Name of the player who made the change. */
    @Column(nullable = false)
    String editor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(16)")
    ItemContainer container;

    @Column(nullable = false, columnDefinition = "varchar(255) character set utf8mb4 collate utf8mb4_bin")
    String groupName;

    @Column(nullable = false)
    int slot;

    /** Base64 NBT of the item, null for an empty slot. */
    @Column(columnDefinition = "mediumtext")
    @Nullable String itemBefore;

    @Column(columnDefinition = "mediumtext")
    @Nullable String itemAfter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(16)")
    EditState state;

    /** Key of the pending change, so that sending it again after a lost answer stores it once; null in the log. */
    @Column(columnDefinition = "varchar(36) character set ascii collate ascii_bin")
    @Nullable String request;
}
