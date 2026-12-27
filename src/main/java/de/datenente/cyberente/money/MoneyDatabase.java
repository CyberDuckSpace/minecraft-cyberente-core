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
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.hibernate.Session;
import org.jspecify.annotations.Nullable;

/**
 * Accounts and log in the database all servers share. Every booking is one transaction: the log entry with its unique
 * key comes first, then one conditional UPDATE per account. The database decides whether there is enough money, never a
 * value read before, so any number of servers can book at the same time.
 */
final class MoneyDatabase {

    static final Class<?>[] ENTITIES = {SQLMoneyAccount.class, SQLMoneyBooking.class};

    private static final String UPDATE_ACCOUNT = "UPDATE money_accounts SET ";
    private static final String OF_PLAYER = " WHERE playerUuid = :player";

    private final MoneyTransactions transactions;
    private final String server;

    /** @param server name of this server, for the log */
    MoneyDatabase(PluginDatabase database, String server) {
        this.transactions = new MoneyTransactions(database);
        this.server = server;
    }

    boolean isConnected() {
        return this.transactions.isConnected();
    }

    // region Bookings
    /**
     * @param mayCommit asked right before the commit; {@code false} takes everything back and fails with a
     *     {@link CancellationException}
     */
    CompletableFuture<Booking> book(BookingRequest request, BooleanSupplier mayCommit) {
        return booking("book " + request, session -> {
            Booking booking = this.apply(session, request);
            if (!mayCommit.getAsBoolean()) throw new CancellationException("Nobody waits for the booking any more");
            return booking;
        });
    }

    /** Sets a balance; the log gets the difference. */
    CompletableFuture<Booking> set(UUID player, long balance, String reason) {
        return booking("set the money of " + player, session -> {
            createAccount(session, player);
            long before = session.createNativeQuery(
                            "SELECT balance FROM money_accounts" + OF_PLAYER + " FOR UPDATE", Long.class)
                    .setParameter("player", player.toString())
                    .getSingleResult();
            if (before == balance) return new Booking(Booking.Status.BOOKED, null, find(session, player));
            String key = BookingRequest.newKey();
            return this.apply(
                    session,
                    before < balance
                            ? BookingRequest.deposit(player, balance - before, reason, key)
                            : BookingRequest.withdraw(player, before - balance, reason, key));
        });
    }

    /** Pays for {@code minutes} of playtime; empty if the player does not have that many (any more). */
    CompletableFuture<Optional<Booking>> payPlaytime(BookingRequest request, int minutes) {
        return this.transactions.run(
                "pay the playtime of " + request.receiver(),
                session -> {
                    int due = session.createNativeMutationQuery(
                                    UPDATE_ACCOUNT + "playMinutes = 0" + OF_PLAYER + " AND playMinutes >= :minutes")
                            .setParameter("player", String.valueOf(request.receiver()))
                            .setParameter("minutes", minutes)
                            .executeUpdate();
                    return due == 0 ? Optional.empty() : Optional.of(this.apply(session, request));
                },
                refusal -> Optional.of(refusal.booking()));
    }

    private Booking apply(Session session, BookingRequest request) {
        if (!this.log(session, request)) return repeated(session, request);
        request.changes().forEach((player, change) -> move(session, player, change));
        Balance payer = request.payer() == null ? null : find(session, request.payer());
        Balance receiver = request.receiver() == null ? null : find(session, request.receiver());
        session.createNativeMutationQuery(
                        "UPDATE money_log SET payerBalance = :payer, receiverBalance = :receiver WHERE bookingKey = :key")
                .setParameter("payer", payer == null ? null : payer.amount(), Long.class)
                .setParameter("receiver", receiver == null ? null : receiver.amount(), Long.class)
                .setParameter("key", request.key())
                .executeUpdate();
        return new Booking(Booking.Status.BOOKED, payer, receiver);
    }

    /** @return false if the key is used; waits for a transaction that is just using it */
    private boolean log(Session session, BookingRequest request) {
        return session.createNativeMutationQuery("INSERT IGNORE INTO money_log"
                                + " (bookingKey, payer, receiver, amount, reason, server, created)"
                                + " VALUES (:key, :payer, :receiver, :amount, :reason, :server, :created)")
                        .setParameter("key", request.key())
                        .setParameter("payer", text(request.payer()), String.class)
                        .setParameter("receiver", text(request.receiver()), String.class)
                        .setParameter("amount", request.amount())
                        .setParameter("reason", request.reason())
                        .setParameter("server", this.server)
                        .setParameter("created", Instant.now())
                        .executeUpdate()
                > 0;
    }

    private static Booking repeated(Session session, BookingRequest request) {
        SQLMoneyBooking first = session.createSelectionQuery(
                        "from SQLMoneyBooking b where b.bookingKey = :key", SQLMoneyBooking.class)
                .setParameter("key", request.key())
                .getSingleResult();
        if (!Objects.equals(first.getPayer(), text(request.payer()))
                || !Objects.equals(first.getReceiver(), text(request.receiver()))) {
            throw new IllegalArgumentException("Booking key " + request.key() + " was used for other players");
        }
        return new Booking(
                Booking.Status.ALREADY_BOOKED,
                request.payer() == null ? null : find(session, request.payer()),
                request.receiver() == null ? null : find(session, request.receiver()));
    }

    private static void move(Session session, UUID player, long change) {
        if (tryMove(session, player, change)) return;
        if (change < 0) throw new Refusal(new Booking(Booking.Status.NOT_ENOUGH, find(session, player), null));
        // Money can come before the first visit
        createAccount(session, player);
        if (tryMove(session, player, change)) return;
        throw new Refusal(new Booking(Booking.Status.ACCOUNT_FULL, null, find(session, player)));
    }

    private static boolean tryMove(Session session, UUID player, long change) {
        return session.createNativeMutationQuery(UPDATE_ACCOUNT + "balance = balance + :change, revision = revision + 1"
                                + OF_PLAYER + " AND balance + :change BETWEEN 0 AND :max")
                        .setParameter("change", change)
                        .setParameter("player", player.toString())
                        .setParameter("max", Amounts.MAX)
                        .executeUpdate()
                > 0;
    }
    // endregion

    // region Accounts
    /** Creates the account or updates its name. */
    CompletableFuture<Void> open(UUID player, String name) {
        String shortName = name.substring(0, Math.min(name.length(), SQLMoneyAccount.NAME_LENGTH));
        return run("open the account of " + player, session -> {
            createAccount(session, player);
            session.createNativeMutationQuery(UPDATE_ACCOUNT + "name = :name, seen = :seen" + OF_PLAYER)
                    .setParameter("name", shortName)
                    .setParameter("seen", Instant.now())
                    .setParameter("player", player.toString())
                    .executeUpdate();
            return null;
        });
    }

    private static void createAccount(Session session, UUID player) {
        session.createNativeMutationQuery("INSERT IGNORE INTO money_accounts"
                        + " (playerUuid, balance, revision, playMinutes) VALUES (:player, 0, 0, 0)")
                .setParameter("player", player.toString())
                .executeUpdate();
    }

    /** Players without an account are missing in the answer. */
    CompletableFuture<Map<UUID, Balance>> balances(Collection<UUID> players) {
        if (players.isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return run("read balances", session -> {
            Map<UUID, Balance> balances = new HashMap<>();
            session.createSelectionQuery(
                            "from SQLMoneyAccount a where a.playerUuid in (:players)", SQLMoneyAccount.class)
                    .setParameterList("players", texts(players))
                    .getResultList()
                    .forEach(row -> balances.put(UUID.fromString(row.getPlayerUuid()), row.toBalance()));
            return balances;
        });
    }

    /** By name, ignoring case; if two players had the name, the one seen last. */
    CompletableFuture<Optional<Account>> find(String name) {
        return run(
                "find an account",
                session -> session
                        .createSelectionQuery(
                                "from SQLMoneyAccount a where lower(a.name) = lower(:name)"
                                        + " order by a.seen desc limit 1",
                                SQLMoneyAccount.class)
                        .setParameter("name", name)
                        .getResultList()
                        .stream()
                        .findFirst()
                        .map(SQLMoneyAccount::toAccount));
    }

    CompletableFuture<List<Account>> top(int limit) {
        return run(
                "load the richest players",
                session -> session
                        .createSelectionQuery(
                                "from SQLMoneyAccount a where a.balance > 0 and a.name is not null"
                                        + " order by a.balance desc, a.name",
                                SQLMoneyAccount.class)
                        .setMaxResults(limit)
                        .getResultList()
                        .stream()
                        .map(SQLMoneyAccount::toAccount)
                        .toList());
    }

    /** Counts one active minute. @return who has {@code due} minutes now */
    CompletableFuture<List<UUID>> addMinute(Collection<UUID> players, int due) {
        return run("count playtime", session -> {
            session.createNativeMutationQuery(
                            UPDATE_ACCOUNT + "playMinutes = playMinutes + 1 WHERE playerUuid IN (:players)")
                    .setParameterList("players", texts(players))
                    .executeUpdate();
            return session
                    .createSelectionQuery(
                            "select a.playerUuid from SQLMoneyAccount a"
                                    + " where a.playerUuid in (:players) and a.playMinutes >= :due",
                            String.class)
                    .setParameterList("players", texts(players))
                    .setParameter("due", due)
                    .getResultList()
                    .stream()
                    .map(UUID::fromString)
                    .toList();
        });
    }

    private static Balance find(Session session, UUID player) {
        return session
                .createNativeQuery("SELECT balance, revision FROM money_accounts" + OF_PLAYER, Object[].class)
                .setParameter("player", player.toString())
                .getResultList()
                .stream()
                .findFirst()
                .map(row -> new Balance(((Number) row[0]).longValue(), ((Number) row[1]).longValue()))
                .orElse(Balance.NONE);
    }
    // endregion

    private CompletableFuture<Booking> booking(String action, Function<Session, Booking> work) {
        return this.transactions.run(action, work, Refusal::booking);
    }

    private <T> CompletableFuture<T> run(String action, Function<Session, T> work) {
        return this.transactions.run(action, work);
    }

    private static @Nullable String text(@Nullable UUID player) {
        return player == null ? null : player.toString();
    }

    private static List<String> texts(Collection<UUID> players) {
        return players.stream().map(UUID::toString).toList();
    }
}
