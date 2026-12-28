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

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.Session;
import org.hibernate.query.CommonQueryContract;
import org.jspecify.annotations.Nullable;

/**
 * One place where a player has money. Only for use inside the transactions of {@link MoneyDatabase}.
 *
 * @param server of a wallet, {@code null} for the account
 */
record Purse(String table, @Nullable String server) {

    /** Shared by all servers: the bank, or all money if there is no bank. */
    static final Purse ACCOUNT = new Purse("money_accounts", null);

    /** The money a player has on one server. */
    static Purse wallet(String server) {
        return new Purse("money_wallets", server);
    }

    /** Where the money of a server is. */
    static Purse of(String server, boolean bank) {
        return bank ? wallet(server) : ACCOUNT;
    }

    private String ofServer() {
        return this.server == null ? "" : " AND server = :server";
    }

    private <T extends CommonQueryContract> T with(T query) {
        if (this.server != null) query.setParameter("server", this.server);
        return query;
    }

    // region Read
    Balance find(Session session, UUID player) {
        return find(session, List.of(player)).getOrDefault(player, Balance.NONE);
    }

    /** Players without this purse are missing in the answer. */
    Map<UUID, Balance> find(Session session, Collection<UUID> players) {
        Map<UUID, Balance> balances = new HashMap<>();
        with(session.createNativeQuery(
                                "SELECT playerUuid, balance, revision FROM " + this.table
                                        + " WHERE playerUuid IN (:players)" + ofServer(),
                                Object[].class)
                        .setParameterList(
                                "players", players.stream().map(UUID::toString).toList()))
                .getResultList()
                .forEach(row -> balances.put(
                        UUID.fromString((String) row[0]),
                        new Balance(((Number) row[1]).longValue(), ((Number) row[2]).longValue())));
        return balances;
    }

    /** The balance, which nobody else can change until the end of the transaction. */
    long lock(Session session, UUID player) {
        return with(session.createNativeQuery(
                                "SELECT balance FROM " + this.table + " WHERE playerUuid = :player" + ofServer()
                                        + " FOR UPDATE",
                                Long.class)
                        .setParameter("player", player.toString()))
                .getSingleResult();
    }
    // endregion

    // region Write
    /** Does nothing if it is there already. */
    void create(Session session, UUID player) {
        String sql = this.server == null
                ? "INSERT IGNORE INTO money_accounts (playerUuid, balance, revision, playMinutes)"
                        + " VALUES (:player, 0, 0, 0)"
                : "INSERT IGNORE INTO money_wallets (playerUuid, server, balance, revision)"
                        + " VALUES (:player, :server, 0, 0)";
        with(session.createNativeMutationQuery(sql).setParameter("player", player.toString()))
                .executeUpdate();
    }

    /** Throws a {@link Refusal} if there is not enough money or no room for more. */
    void move(Session session, UUID player, long change) {
        if (tryMove(session, player, change)) return;
        if (change < 0) throw new Refusal(new Booking(Booking.Status.NOT_ENOUGH, find(session, player), null));
        // Money can come before the first visit
        create(session, player);
        if (tryMove(session, player, change)) return;
        throw new Refusal(new Booking(Booking.Status.ACCOUNT_FULL, null, find(session, player)));
    }

    private boolean tryMove(Session session, UUID player, long change) {
        return with(session.createNativeMutationQuery("UPDATE " + this.table
                                        + " SET balance = balance + :change, revision = revision + 1"
                                        + " WHERE playerUuid = :player AND balance + :change BETWEEN 0 AND :max"
                                        + ofServer())
                                .setParameter("change", change)
                                .setParameter("player", player.toString())
                                .setParameter("max", Amounts.MAX))
                        .executeUpdate()
                > 0;
    }
    // endregion
}
