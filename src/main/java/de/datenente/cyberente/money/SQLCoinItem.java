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

import de.datenente.cyberente.modes.PlayMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Money in an item: what it is worth and whether it still is. Only {@link CoinDatabase} writes it, rows stay forever. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "money_coins", indexes = @Index(name = "money_coins_owner", columnList = "owner"))
public class SQLCoinItem {

    /** Random, nobody can guess it. The item has it, too. */
    @Id
    @Column(columnDefinition = SQLMoneyAccount.UUID_COLUMN)
    private String coinNumber;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = BookingRequest.MAX_REASON)
    private String reason;

    /** Server that made it. */
    @Column(nullable = false, length = 32)
    private String server;

    /** The mode its money is for, see {@link PlayMode#stored()}. */
    @Column(length = PlayMode.ID_LENGTH)
    private String playMode;

    @Column(nullable = false)
    private Instant created;

    /** Who gets it first; missing if it is for nobody in particular, such as loot. */
    @Column(columnDefinition = SQLMoneyAccount.UUID_COLUMN)
    private String owner;

    /** When the owner had it in the inventory. Until then the money can go back to them. */
    private Instant delivered;

    /** When it was paid in; missing as long as it is worth something. */
    private Instant redeemed;

    @Column(columnDefinition = SQLMoneyAccount.UUID_COLUMN)
    private String redeemedBy;

    /** Server whose money it became. */
    @Column(length = 32)
    private String redeemedOn;
}
