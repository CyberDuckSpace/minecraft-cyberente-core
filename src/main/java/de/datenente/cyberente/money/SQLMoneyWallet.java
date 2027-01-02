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
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * The money a player has on one server or group, if there is a bank; what is on the bank is in {@link SQLMoneyAccount}. Only for
 * the layout of the table, {@link Purse} reads and writes it.
 */
@Getter
@NoArgsConstructor
@DataOf(DataKind.WALLET)
@Entity
@Table(name = "money_wallets")
@IdClass(SQLMoneyWallet.Key.class)
public class SQLMoneyWallet implements Scoped {

    @Id
    @Column(columnDefinition = SQLMoneyAccount.UUID_COLUMN)
    private String playerUuid;

    /** {@link Scoped}: key of the server or group of {@code wallet} (ADR-074). */
    @Id
    @Column(length = Scoped.LENGTH)
    private String scope;

    @Column(nullable = false)
    private long balance;

    /** See {@link Balance#revision()}. */
    @Column(nullable = false)
    private long revision;

    /** When a purse one mode had of its own was added to the one of all modes, see {@link PocketMerge}; its balance stays. */
    private Instant counted;

    /** Both columns together. */
    public record Key(String playerUuid, String scope) implements Serializable {}
}
