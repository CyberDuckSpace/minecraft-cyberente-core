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

import de.datenente.cyberente.hibernate.PluginDatabase;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.hibernate.Session;
import org.jspecify.annotations.Nullable;

/**
 * The items that hold money, in the database all servers share. Making one and paying one in are one transaction each,
 * with the log and the {@link Purse} of this server. Only what is written here counts, never the item: a single
 * conditional UPDATE decides who gets the money, so an item pays once however often it is copied and clicked.
 */
final class CoinDatabase {

    private static final String REDEEM_KEY = "coin:redeem:";

    private final MoneyTransactions transactions;
    private final String server;
    private final MoneyLog log;
    private final Purse purse;

    /**
     * @param server name of this server, for the log and the items
     * @param scopes where the money of this server is
     * @param bank whether each server has its own wallets
     */
    CoinDatabase(PluginDatabase database, String server, MoneyScopes scopes, boolean bank) {
        this.transactions = new MoneyTransactions(database);
        this.server = server;
        this.log = new MoneyLog(server);
        this.purse = scopes.purse(bank);
    }

    /** Takes the money, if somebody pays, and writes the item down. Hand it out only afterwards. */
    CompletableFuture<Booking> issue(CoinIssue issue) {
        return this.transactions.run("make a coin item", session -> this.issue(session, issue), Refusal::booking);
    }

    private Booking issue(Session session, CoinIssue issue) {
        String payer = text(issue.payer());
        if (!this.log.add(session, payer, null, issue.amount(), issue.reason(), issue.key())) {
            // After a lost connection this is the second try of a commit that did arrive
            boolean isOurs = session.find(SQLCoinItem.class, issue.number().toString()) != null;
            return new Booking(
                    isOurs ? Booking.Status.BOOKED : Booking.Status.ALREADY_BOOKED,
                    this.balance(session, issue.payer()),
                    null);
        }
        if (issue.payer() != null) this.purse.move(session, issue.payer(), -issue.amount());
        session.createNativeMutationQuery("INSERT INTO money_coins (coinNumber, amount, reason, server, created, owner)"
                        + " VALUES (:number, :amount, :reason, :server, :created, :owner)")
                .setParameter("number", issue.number().toString())
                .setParameter("amount", issue.amount())
                .setParameter("reason", issue.reason())
                .setParameter("server", this.server)
                .setParameter("created", Instant.now())
                .setParameter("owner", text(issue.owner()), String.class)
                .executeUpdate();
        return this.log.booked(session, issue.key(), this.balance(session, issue.payer()), null);
    }

    private @Nullable Balance balance(Session session, @Nullable UUID player) {
        return player == null ? null : this.purse.find(session, player);
    }

    /** The owner has the item, so the money does not go back any more. */
    CompletableFuture<Void> delivered(UUID number) {
        return this.transactions.run("note a delivered coin item", session -> {
            session.createNativeMutationQuery("UPDATE money_coins SET delivered = :now WHERE coinNumber = :number")
                    .setParameter("now", Instant.now())
                    .setParameter("number", number.toString())
                    .executeUpdate();
            return null;
        });
    }

    /** Items of this server that never reached the player, because the server or the player was gone. */
    CompletableFuture<List<UUID>> undelivered(UUID player, Instant before) {
        return this.transactions.run(
                "look for lost coin items",
                session -> session
                        .createSelectionQuery(
                                "select c.coinNumber from SQLCoinItem c where c.owner = :player and c.server = :server"
                                        + " and c.delivered is null and c.redeemed is null and c.created < :before",
                                String.class)
                        .setParameter("player", player.toString())
                        .setParameter("server", this.server)
                        .setParameter("before", before)
                        .getResultList()
                        .stream()
                        .map(UUID::fromString)
                        .toList());
    }

    /** Pays an item in, at most once on all servers. */
    CompletableFuture<Redemption> redeem(UUID player, UUID number, String reason) {
        return this.transactions.run(
                "pay in a coin item for " + player,
                session -> this.redeem(session, player, number, reason),
                full -> new Redemption(Redemption.Status.ACCOUNT_FULL, 0, null));
    }

    private Redemption redeem(Session session, UUID player, UUID number, String reason) {
        boolean isFirst = session.createNativeMutationQuery(
                                "UPDATE money_coins SET redeemed = :now, redeemedBy = :player, redeemedOn = :server"
                                        + " WHERE coinNumber = :number AND redeemed IS NULL")
                        .setParameter("now", Instant.now())
                        .setParameter("player", player.toString())
                        .setParameter("server", this.server)
                        .setParameter("number", number.toString())
                        .executeUpdate()
                > 0;
        SQLCoinItem coin = session.find(SQLCoinItem.class, number.toString());
        if (coin == null) return new Redemption(Redemption.Status.UNKNOWN, 0, null);
        long amount = coin.getAmount();
        if (!isFirst) {
            boolean isOwn = player.toString().equals(coin.getRedeemedBy());
            return new Redemption(isOwn ? Redemption.Status.ALREADY_YOURS : Redemption.Status.COPY, amount, null);
        }
        String key = REDEEM_KEY + number;
        if (!this.log.add(session, null, player.toString(), amount, reason, key)) {
            throw new IllegalStateException("Coin item " + number + " is in the log, but was not paid in");
        }
        this.purse.move(session, player, amount);
        Balance balance = this.purse.find(session, player);
        this.log.booked(session, key, null, balance);
        return new Redemption(Redemption.Status.PAID, amount, balance);
    }

    private static @Nullable String text(@Nullable UUID player) {
        return player == null ? null : player.toString();
    }
}
