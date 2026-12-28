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
package de.datenente.cyberente.friends;

import de.datenente.cyberente.hibernate.SharedColumns;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * A friendship or a request, see {@link Relation}: one line for both players, so it cannot be there in only one direction.
 * Only describes the table.
 */
@Entity
@Table(name = "friend_relations", indexes = @Index(name = "friend_relations_second", columnList = "secondUuid"))
@IdClass(SQLFriendRelation.Key.class)
public class SQLFriendRelation {

    @Id
    @Column(columnDefinition = SharedColumns.UUID)
    String firstUuid;

    @Id
    @Column(columnDefinition = SharedColumns.UUID)
    String secondUuid;

    /** Name of a {@link RelationState}. */
    @Column(nullable = false, length = 32)
    String state;

    @Column(nullable = false, columnDefinition = SharedColumns.UUID)
    String requesterUuid;

    @Column(nullable = false, columnDefinition = SharedColumns.TIME)
    LocalDateTime changed;

    /** Both columns together. */
    public record Key(String firstUuid, String secondUuid) implements Serializable {}
}
