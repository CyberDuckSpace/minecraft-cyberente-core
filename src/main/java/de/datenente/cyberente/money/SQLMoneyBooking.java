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
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** The log: one row per booking, written in the transaction that moves the money. */
@Getter
@NoArgsConstructor
@Entity
@Table(
        name = "money_log",
        indexes = {
            @Index(name = "money_log_payer", columnList = "payer"),
            @Index(name = "money_log_receiver", columnList = "receiver")
        })
public class SQLMoneyBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            nullable = false,
            unique = true,
            columnDefinition = "varchar(160) character set ascii collate ascii_bin not null")
    private String bookingKey;

    @Column(columnDefinition = SQLMoneyAccount.UUID_COLUMN)
    private String payer;

    @Column(columnDefinition = SQLMoneyAccount.UUID_COLUMN)
    private String receiver;

    @Column(nullable = false)
    private long amount;

    /** Balance afterwards. */
    private Long payerBalance;

    /** Balance afterwards. */
    private Long receiverBalance;

    @Column(nullable = false, length = BookingRequest.MAX_REASON)
    private String reason;

    /** Name of the server in {@code config.json}. */
    @Column(nullable = false, length = 32)
    private String server;

    /** See {@link PlayMode#stored()}. */
    @Column(length = PlayMode.ID_LENGTH)
    private String playMode;

    @Column(nullable = false)
    private Instant created;
}
