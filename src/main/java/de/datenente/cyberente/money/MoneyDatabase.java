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
 * key comes first, then one conditional UPDATE per {@link Purse}. The database decides whether there is enough money, never a
 * value read before, so any number of servers can book at the same time.
 */
final class MoneyDatabase {

    private static final String TO_BANK = "bank deposit";
    private static final String FROM_BANK = "bank withdraw";

    private static final String UPDATE_ACCOUNT = "UPDATE money_accounts SET ";
    private static final String OF_PLAYER = " WHERE playerUuid = :player";

    private final MoneyTransactions transactions;
    private final String server;
    /** Where the money of this server is: with a bank in a wallet, else directly in the account. */
    private final Purse purse;

    private final boolean bank;

    /**
     * @param server name of this server, for the log and the wallets
     * @param bank whether each server has its own wallets
     */
    MoneyDatabase(PluginDatabase database, String server, boolean bank) {
        this.transactions = new MoneyTransactions(database);
        this.server = server;
        this.bank = bank;
        this.purse = bank ? Purse.wallet(server) : Purse.ACCOUNT;
    }

    static Class<?>[] entities(boolean bank) {
        return bank
                ? new Class<?>[] {SQLMoneyAccount.class, SQLMoneyBooking.class, SQLMoneyWallet.class}
                : new Class<?>[] {SQLMoneyAccount.class, SQLMoneyBooking.class};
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
            this.purse.create(session, player);
            long before = this.purse.lock(session, player);
            if (before == balance) return new Booking(Booking.Status.BOOKED, null, this.purse.find(session, player));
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

    /**
     * Moves money of a player between this server and the bank, all or nothing. In the log the player is payer and
     * receiver.
     */
    CompletableFuture<Booking> moveToBank(UUID player, long amount, String key) {
        return booking("bring money to the bank for " + player, session -> {
            String name = player.toString();
            if (!this.log(session, name, name, amount, TO_BANK, key)) {
                return repeated(session, name, name, key, this.purse, Purse.ACCOUNT);
            }
            // The wallet always first: two moves against each other then do not block each other
            this.purse.move(session, player, -amount);
            Purse.ACCOUNT.move(session, player, amount);
            return this.booked(session, key, this.purse.find(session, player), Purse.ACCOUNT.find(session, player));
        });
    }

    /** See {@link #moveToBank}. */
    CompletableFuture<Booking> moveFromBank(UUID player, long amount, String key) {
        return booking("get money from the bank for " + player, session -> {
            String name = player.toString();
            if (!this.log(session, name, name, amount, FROM_BANK, key)) {
                return repeated(session, name, name, key, Purse.ACCOUNT, this.purse);
            }
            this.purse.move(session, player, amount);
            Purse.ACCOUNT.move(session, player, -amount);
            return this.booked(session, key, Purse.ACCOUNT.find(session, player), this.purse.find(session, player));
        });
    }

    private Booking apply(Session session, BookingRequest request) {
        String from = text(request.payer());
        String to = text(request.receiver());
        if (!this.log(session, from, to, request.amount(), request.reason(), request.key())) {
            return repeated(session, from, to, request.key(), this.purse, this.purse);
        }
        request.changes().forEach((player, change) -> this.purse.move(session, player, change));
        return this.booked(
                session,
                request.key(),
                request.payer() == null ? null : this.purse.find(session, request.payer()),
                request.receiver() == null ? null : this.purse.find(session, request.receiver()));
    }

    /** Adds the new balances to the log. */
    private Booking booked(Session session, String key, @Nullable Balance payer, @Nullable Balance receiver) {
        session.createNativeMutationQuery(
                        "UPDATE money_log SET payerBalance = :payer, receiverBalance = :receiver WHERE bookingKey = :key")
                .setParameter("payer", payer == null ? null : payer.amount(), Long.class)
                .setParameter("receiver", receiver == null ? null : receiver.amount(), Long.class)
                .setParameter("key", key)
                .executeUpdate();
        return new Booking(Booking.Status.BOOKED, payer, receiver);
    }

    /** @return false if the key is used; waits for a transaction that is just using it */
    private boolean log(
            Session session,
            @Nullable String payer,
            @Nullable String receiver,
            long amount,
            String reason,
            String key) {
        return session.createNativeMutationQuery("INSERT IGNORE INTO money_log"
                                + " (bookingKey, payer, receiver, amount, reason, server, created)"
                                + " VALUES (:key, :payer, :receiver, :amount, :reason, :server, :created)")
                        .setParameter("key", key)
                        .setParameter("payer", payer, String.class)
                        .setParameter("receiver", receiver, String.class)
                        .setParameter("amount", amount)
                        .setParameter("reason", reason)
                        .setParameter("server", this.server)
                        .setParameter("created", Instant.now())
                        .executeUpdate()
                > 0;
    }

    /** @param payerPurse where the money of the payer is, {@code receiverPurse} that of the receiver */
    private static Booking repeated(
            Session session,
            @Nullable String payer,
            @Nullable String receiver,
            String key,
            Purse payerPurse,
            Purse receiverPurse) {
        SQLMoneyBooking first = session.createSelectionQuery(
                        "from SQLMoneyBooking b where b.bookingKey = :key", SQLMoneyBooking.class)
                .setParameter("key", key)
                .getSingleResult();
        if (!Objects.equals(first.getPayer(), payer) || !Objects.equals(first.getReceiver(), receiver)) {
            throw new IllegalArgumentException("Booking key " + key + " was used for other players");
        }
        return new Booking(
                Booking.Status.ALREADY_BOOKED,
                payer == null ? null : payerPurse.find(session, UUID.fromString(payer)),
                receiver == null ? null : receiverPurse.find(session, UUID.fromString(receiver)));
    }
    // endregion

    // region Accounts
    /** Creates the account or updates its name. */
    CompletableFuture<Void> open(UUID player, String name) {
        String shortName = name.substring(0, Math.min(name.length(), SQLMoneyAccount.NAME_LENGTH));
        return run("open the account of " + player, session -> {
            Purse.ACCOUNT.create(session, player);
            if (this.bank) this.purse.create(session, player);
            session.createNativeMutationQuery(UPDATE_ACCOUNT + "name = :name, seen = :seen" + OF_PLAYER)
                    .setParameter("name", shortName)
                    .setParameter("seen", Instant.now())
                    .setParameter("player", player.toString())
                    .executeUpdate();
            return null;
        });
    }

    /** Players without an account are missing in the answer. */
    CompletableFuture<Map<UUID, Balance>> balances(Collection<UUID> players) {
        if (players.isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return run("read balances", session -> this.purse.find(session, players));
    }

    /** What the player has on the bank. */
    CompletableFuture<Balance> onBank(UUID player) {
        return run("read the bank", session -> Purse.ACCOUNT.find(session, player));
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
                        .map(account -> this.withPurse(session, account)));
    }

    private Account withPurse(Session session, SQLMoneyAccount row) {
        Account account = row.toAccount();
        if (!this.bank) return account;
        long balance = this.purse.find(session, account.player()).amount();
        return new Account(account.player(), account.name(), balance);
    }

    /** With a bank all money of a player counts: that on the bank and on every server. */
    CompletableFuture<List<Account>> top(int limit) {
        String wallets = this.bank
                ? " + COALESCE((SELECT SUM(w.balance) FROM money_wallets w WHERE w.playerUuid = a.playerUuid), 0)"
                : "";
        return run(
                "load the richest players",
                session -> session
                        .createNativeQuery(
                                "SELECT a.playerUuid, a.name, a.balance" + wallets + " AS total FROM money_accounts a"
                                        + " WHERE a.name IS NOT NULL HAVING total > 0 ORDER BY total DESC, a.name",
                                Object[].class)
                        .setMaxResults(limit)
                        .getResultList()
                        .stream()
                        .map(row -> new Account(
                                UUID.fromString((String) row[0]), (String) row[1], ((Number) row[2]).longValue()))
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
