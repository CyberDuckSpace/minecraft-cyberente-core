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
import org.hibernate.query.NativeQuery;
import org.jspecify.annotations.Nullable;

/**
 * Money of one mode and the log in the database all servers share; the accounts are the same for all modes. Every booking is
 * one transaction: the log entry with its unique key comes first, then one conditional UPDATE per {@link Purse}. The database
 * decides whether there is enough money, never a value read before, so any number of servers and modes can book at the same
 * time.
 */
final class MoneyDatabase {

    static final String TO_BANK = "bank deposit";
    static final String FROM_BANK = "bank withdraw";

    private static final String UPDATE_ACCOUNT = "UPDATE money_accounts SET ";
    private static final String OF_PLAYER = " WHERE scope = :scope AND playerUuid = :player";

    private final MoneyTransactions transactions;
    private final MoneyLog log;
    /** What the players have with them in this mode. Without a bank that of the main mode is the account. */
    private final Purse purse;

    /** One per player for all modes: the bank, his name and his playtime. */
    private final Purse account;

    /** Whether the balance of the account belongs to what a player has in this mode. */
    private final boolean countsAccount;

    /**
     * @param server name of this server, for the log
     * @param scopes where the money of this server is
     * @param bank whether each server has its own wallets
     */
    MoneyDatabase(PluginDatabase database, String server, MoneyScopes scopes, boolean bank, PlayMode mode) {
        this.transactions = new MoneyTransactions(database);
        this.log = new MoneyLog(server, mode);
        this.account = scopes.account();
        this.purse = scopes.purse(mode, bank);
        this.countsAccount = bank || this.isInAccount();
    }

    static Class<?>[] entities() {
        return new Class<?>[] {SQLMoneyAccount.class, SQLMoneyBooking.class, SQLCoinItem.class, SQLMoneyWallet.class};
    }

    private boolean isInAccount() {
        return this.purse.equals(this.account);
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
                            .setParameter("scope", this.account.scope())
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
            if (!this.log.add(session, name, name, amount, TO_BANK, key)) {
                return repeated(session, name, name, key, this.purse, this.account);
            }
            // The wallet always first: two moves against each other then do not block each other
            this.purse.move(session, player, -amount);
            this.account.move(session, player, amount);
            return this.log.booked(session, key, this.purse.find(session, player), this.account.find(session, player));
        });
    }

    /** See {@link #moveToBank}. */
    CompletableFuture<Booking> moveFromBank(UUID player, long amount, String key) {
        return booking("get money from the bank for " + player, session -> {
            String name = player.toString();
            if (!this.log.add(session, name, name, amount, FROM_BANK, key)) {
                return repeated(session, name, name, key, this.account, this.purse);
            }
            this.purse.move(session, player, amount);
            this.account.move(session, player, -amount);
            return this.log.booked(session, key, this.account.find(session, player), this.purse.find(session, player));
        });
    }

    private Booking apply(Session session, BookingRequest request) {
        String from = text(request.payer());
        String to = text(request.receiver());
        if (!this.log.add(session, from, to, request.amount(), request.reason(), request.key())) {
            return repeated(session, from, to, request.key(), this.purse, this.purse);
        }
        request.changes().forEach((player, change) -> this.purse.move(session, player, change));
        return this.log.booked(
                session,
                request.key(),
                request.payer() == null ? null : this.purse.find(session, request.payer()),
                request.receiver() == null ? null : this.purse.find(session, request.receiver()));
    }

    /**
     * The key was used before, maybe in another mode: then its money is there, and nothing happens here.
     *
     * @param payerPurse where the money of the payer is, {@code receiverPurse} that of the receiver
     */
    private Booking repeated(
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
    /** Creates account and purse or updates the name. */
    CompletableFuture<Void> open(UUID player, String name) {
        String shortName = name.substring(0, Math.min(name.length(), SQLMoneyAccount.NAME_LENGTH));
        return run("open the account of " + player, session -> {
            this.account.create(session, player);
            if (!this.isInAccount()) this.purse.create(session, player);
            session.createNativeMutationQuery(UPDATE_ACCOUNT + "name = :name, seen = :seen" + OF_PLAYER)
                    .setParameter("scope", this.account.scope())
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
        return run("read the bank", session -> this.account.find(session, player));
    }

    /** By name, ignoring case; if two players had the name, the one seen last. */
    CompletableFuture<Optional<Account>> find(String name) {
        return run(
                "find an account",
                session -> session
                        .createSelectionQuery(
                                "from SQLMoneyAccount a where a.scope = :scope and lower(a.name) = lower(:name)"
                                        + " order by a.seen desc limit 1",
                                SQLMoneyAccount.class)
                        .setParameter("scope", this.account.scope())
                        .setParameter("name", name)
                        .getResultList()
                        .stream()
                        .findFirst()
                        .map(account -> this.withPurse(session, account)));
    }

    private Account withPurse(Session session, SQLMoneyAccount row) {
        Account account = row.toAccount();
        if (this.isInAccount()) return account;
        long balance = this.purse.find(session, account.player()).amount();
        return new Account(account.player(), account.name(), balance);
    }

    /**
     * What the players have in this mode, with the bank if there is one. Purses of other modes and servers do not count. Each
     * player has one account, so nobody is listed twice.
     */
    CompletableFuture<List<Account>> top(int limit) {
        String account = this.countsAccount ? "0 + a.balance" : "0";
        String wallet = this.isInAccount()
                ? ""
                : " + COALESCE((SELECT w.balance FROM money_wallets w WHERE w.playerUuid = a.playerUuid"
                        + " AND w.scope = :wallet), 0)";
        return run("load the richest players", session -> {
            NativeQuery<Object[]> query = session.createNativeQuery(
                            "SELECT a.playerUuid, a.name, " + account + wallet
                                    + " AS total FROM money_accounts a"
                                    + " WHERE a.scope = :scope AND a.name IS NOT NULL"
                                    + " HAVING total > 0 ORDER BY total DESC, a.name",
                            Object[].class)
                    .setParameter("scope", this.account.scope());
            if (!this.isInAccount()) query.setParameter("wallet", this.purse.scope());
            return query.setMaxResults(limit).getResultList().stream()
                    .map(row -> new Account(
                            UUID.fromString((String) row[0]), (String) row[1], ((Number) row[2]).longValue()))
                    .toList();
        });
    }

    /** Counts one active minute, in whichever mode. @return who has {@code due} minutes now */
    CompletableFuture<List<UUID>> addMinute(Collection<UUID> players, int due) {
        return run("count playtime", session -> {
            session.createNativeMutationQuery(UPDATE_ACCOUNT
                            + "playMinutes = playMinutes + 1 WHERE scope = :scope AND playerUuid IN (:players)")
                    .setParameter("scope", this.account.scope())
                    .setParameterList("players", texts(players))
                    .executeUpdate();
            return session
                    .createSelectionQuery(
                            "select a.playerUuid from SQLMoneyAccount a"
                                    + " where a.scope = :scope and a.playerUuid in (:players) and a.playMinutes >= :due",
                            String.class)
                    .setParameter("scope", this.account.scope())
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
