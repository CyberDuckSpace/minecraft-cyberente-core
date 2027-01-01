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
import java.time.Instant;
import org.hibernate.Session;
import org.jspecify.annotations.Nullable;

/**
 * Writes {@code money_log}, one row per booking. Only for use inside the transaction that moves the money.
 *
 * @param server name of this server
 * @param mode whose money it is
 */
record MoneyLog(String server, PlayMode mode) {

    /** @return false if the key is used; waits for a transaction that is just using it */
    boolean add(
            Session session,
            @Nullable String payer,
            @Nullable String receiver,
            long amount,
            String reason,
            String key) {
        return session.createNativeMutationQuery("INSERT IGNORE INTO money_log"
                                + " (bookingKey, payer, receiver, amount, reason, server, playMode, created)"
                                + " VALUES (:key, :payer, :receiver, :amount, :reason, :server, :mode, :created)")
                        .setParameter("key", key)
                        .setParameter("payer", payer, String.class)
                        .setParameter("receiver", receiver, String.class)
                        .setParameter("amount", amount)
                        .setParameter("reason", reason)
                        .setParameter("server", this.server)
                        .setParameter("mode", this.mode.stored(), String.class)
                        .setParameter("created", Instant.now())
                        .executeUpdate()
                > 0;
    }

    /** Adds the balances afterwards. */
    Booking booked(Session session, String key, @Nullable Balance payer, @Nullable Balance receiver) {
        session.createNativeMutationQuery(
                        "UPDATE money_log SET payerBalance = :payer, receiverBalance = :receiver WHERE bookingKey = :key")
                .setParameter("payer", payer == null ? null : payer.amount(), Long.class)
                .setParameter("receiver", receiver == null ? null : receiver.amount(), Long.class)
                .setParameter("key", key)
                .executeUpdate();
        return new Booking(Booking.Status.BOOKED, payer, receiver);
    }
}
