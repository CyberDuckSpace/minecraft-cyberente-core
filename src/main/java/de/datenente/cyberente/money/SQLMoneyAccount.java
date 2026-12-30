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
package de.datenente.cyberente.money;

import de.datenente.cyberente.hibernate.DataOf;
import de.datenente.cyberente.hibernate.Scoped;
import de.datenente.cyberente.serverdata.DataKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * The bank of a player, or all his money without a bank; shared by the servers of the group of {@code bank} (ADR-074).
 * Only {@link MoneyDatabase} writes it, with single UPDATEs.
 */
@Getter
@NoArgsConstructor
@DataOf(DataKind.BANK)
@Entity
@Table(name = "money_accounts", indexes = @Index(name = "money_accounts_balance", columnList = "balance"))
@IdClass(SQLMoneyAccount.Key.class)
public class SQLMoneyAccount implements Scoped {

    /** Binary: compared exactly, not like text. */
    static final String UUID_COLUMN = "varchar(36) character set ascii collate ascii_bin";

    static final int NAME_LENGTH = 64;

    @Id
    @Column(length = Scoped.LENGTH)
    private String scope;

    @Id
    @Column(columnDefinition = UUID_COLUMN)
    private String playerUuid;

    /** Last known name; missing if money came before the first visit. */
    @Column(length = NAME_LENGTH)
    private String name;

    @Column(nullable = false)
    private long balance;

    /** See {@link Balance#revision()}. */
    @Column(nullable = false)
    private long revision;

    /** Active minutes since the last reward for playtime. */
    @Column(nullable = false)
    private int playMinutes;

    /** Last visit on any server. */
    private Instant seen;

    Balance toBalance() {
        return new Balance(this.balance, this.revision);
    }

    Account toAccount() {
        return new Account(UUID.fromString(this.playerUuid), this.name == null ? "?" : this.name, this.balance);
    }

    /** Both columns together. */
    public record Key(String scope, String playerUuid) implements Serializable {}
}
