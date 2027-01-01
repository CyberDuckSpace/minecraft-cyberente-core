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
import de.datenente.cyberente.modes.PlayMode;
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
    private final MoneyScopes scopes;
    private final boolean bank;

    /**
     * @param server name of this server, for the log and the items
     * @param scopes where the money of this server is, in the main mode
     * @param bank whether each server has its own wallets
     */
    CoinDatabase(PluginDatabase database, String server, MoneyScopes scopes, boolean bank) {
        this.transactions = new MoneyTransactions(database);
        this.server = server;
        this.scopes = scopes;
        this.bank = bank;
    }

    private MoneyLog log(PlayMode mode) {
        return new MoneyLog(this.server, mode);
    }

    private Purse purse(PlayMode mode) {
        return this.scopes.in(mode).purse(this.bank);
    }

    /** Takes the money, if somebody pays, and writes the item down. Hand it out only afterwards. */
    CompletableFuture<Booking> issue(CoinIssue issue) {
        return this.transactions.run("make a coin item", session -> this.issue(session, issue), Refusal::booking);
    }

    private Booking issue(Session session, CoinIssue issue) {
        String payer = text(issue.payer());
        MoneyLog log = log(issue.mode());
        if (!log.add(session, payer, null, issue.amount(), issue.reason(), issue.key())) {
            // After a lost connection this is the second try of a commit that did arrive
            boolean isOurs = session.find(SQLCoinItem.class, issue.number().toString()) != null;
            return new Booking(
                    isOurs ? Booking.Status.BOOKED : Booking.Status.ALREADY_BOOKED, this.balance(session, issue), null);
        }
        if (issue.payer() != null) purse(issue.mode()).move(session, issue.payer(), -issue.amount());
        session.createNativeMutationQuery(
                        "INSERT INTO money_coins (coinNumber, amount, reason, server, playMode, created, owner)"
                                + " VALUES (:number, :amount, :reason, :server, :mode, :created, :owner)")
                .setParameter("number", issue.number().toString())
                .setParameter("amount", issue.amount())
                .setParameter("reason", issue.reason())
                .setParameter("server", this.server)
                .setParameter("mode", issue.mode().stored(), String.class)
                .setParameter("created", Instant.now())
                .setParameter("owner", text(issue.owner()), String.class)
                .executeUpdate();
        return log.booked(session, issue.key(), this.balance(session, issue), null);
    }

    private @Nullable Balance balance(Session session, CoinIssue issue) {
        return issue.payer() == null ? null : purse(issue.mode()).find(session, issue.payer());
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

    /**
     * Pays an item in, at most once on all servers; the money goes to the mode it is from.
     *
     * @param where only an item of this mode is paid, {@code null} for any
     */
    CompletableFuture<Redemption> redeem(UUID player, UUID number, String reason, @Nullable PlayMode where) {
        return this.transactions.run(
                "pay in a coin item for " + player,
                session -> this.redeem(session, player, number, reason, where),
                full -> new Redemption(Redemption.Status.ACCOUNT_FULL, 0, PlayMode.MAIN, null));
    }

    private Redemption redeem(Session session, UUID player, UUID number, String reason, @Nullable PlayMode where) {
        // A row from before has no mode, that is the main one
        String main = PlayMode.MAIN.id();
        boolean isFirst = session.createNativeMutationQuery(
                                "UPDATE money_coins SET redeemed = :now, redeemedBy = :player, redeemedOn = :server"
                                        + " WHERE coinNumber = :number AND redeemed IS NULL"
                                        + " AND COALESCE(playMode, :main) = COALESCE(:mode, playMode, :main)")
                        .setParameter("main", main)
                        .setParameter("mode", where == null ? null : where.id(), String.class)
                        .setParameter("now", Instant.now())
                        .setParameter("player", player.toString())
                        .setParameter("server", this.server)
                        .setParameter("number", number.toString())
                        .executeUpdate()
                > 0;
        SQLCoinItem coin = session.find(SQLCoinItem.class, number.toString());
        if (coin == null) return new Redemption(Redemption.Status.UNKNOWN, 0, PlayMode.MAIN, null);
        long amount = coin.getAmount();
        PlayMode mode = PlayMode.ofStored(coin.getPlayMode());
        if (!isFirst && coin.getRedeemed() == null) {
            return new Redemption(Redemption.Status.OTHER_MODE, amount, mode, null);
        }
        if (!isFirst) {
            boolean isOwn = player.toString().equals(coin.getRedeemedBy());
            return new Redemption(isOwn ? Redemption.Status.ALREADY_YOURS : Redemption.Status.COPY, amount, mode, null);
        }
        String key = REDEEM_KEY + number;
        MoneyLog log = log(mode);
        if (!log.add(session, null, player.toString(), amount, reason, key)) {
            throw new IllegalStateException("Coin item " + number + " is in the log, but was not paid in");
        }
        Purse purse = purse(mode);
        purse.move(session, player, amount);
        Balance balance = purse.find(session, player);
        log.booked(session, key, null, balance);
        return new Redemption(Redemption.Status.PAID, amount, mode, balance);
    }

    private static @Nullable String text(@Nullable UUID player) {
        return player == null ? null : player.toString();
    }
}
