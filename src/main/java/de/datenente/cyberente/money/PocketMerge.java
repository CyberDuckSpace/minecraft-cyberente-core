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
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import org.hibernate.Session;
import org.hibernate.query.NativeQuery;
import org.jetbrains.annotations.Nullable;

/**
 * Adds what players had in the purses of the modes to the one purse they have now. The old rows stay with their balance and
 * are marked as counted. Mark, log and money are one transaction per old purse: after a crash it is either done or not
 * begun, and of two servers the second one finds the mark. So it can run any number of times.
 */
final class PocketMerge {

    static final String REASON = "pocket merge";

    /** A purse of before. */
    private record OldPurse(UUID player, String scope) {}

    private final MoneyTransactions transactions;
    private final Logger logger;
    private final String server;
    private final String prefix;
    private final Purse purse;
    private final AtomicBoolean isRunning = new AtomicBoolean();
    private volatile boolean isDone;

    /**
     * @param server name of this server, for the log
     * @param bank whether each server has its own wallets
     */
    PocketMerge(PluginDatabase database, String server, MoneyScopes scopes, boolean bank) {
        this.transactions = new MoneyTransactions(database);
        this.logger = database.getHibernateConnection().getLogger();
        this.server = server;
        this.prefix = scopes.oldPurses();
        this.purse = scopes.purse(bank);
    }

    /** Whether {@link #mergeAll} has looked at all old purses since the start. */
    boolean isDone() {
        return this.isDone;
    }

    /** All players of this server, also those who never come back. Never fails: what is open stays for the next time. */
    CompletableFuture<Void> mergeAll() {
        if (!this.isRunning.compareAndSet(false, true)) return CompletableFuture.completedFuture(null);
        return this.transactions
                .run("look for money of the modes", session -> this.open(session, null))
                .thenCompose(this::merge)
                .handle((done, error) -> {
                    this.isDone = error == null;
                    this.isRunning.set(false);
                    return null;
                });
    }

    /** One player, before he sees his money. Never fails. */
    CompletableFuture<Void> merge(UUID player) {
        return this.transactions
                .run("look for money of " + player + " in the modes", session -> this.open(session, player))
                .thenCompose(this::merge)
                .exceptionally(error -> null);
    }

    /** One after the other: a server with many players does not fill the pool with it. */
    private CompletableFuture<Void> merge(Collection<OldPurse> purses) {
        CompletableFuture<Void> all = CompletableFuture.completedFuture(null);
        for (OldPurse old : purses) all = all.thenCompose(done -> this.merge(old));
        return all;
    }

    private List<OldPurse> open(Session session, @Nullable UUID player) {
        String ofPlayer = player == null ? "" : " AND playerUuid = :player";
        NativeQuery<Object[]> query = session.createNativeQuery(
                        "SELECT playerUuid, scope FROM money_wallets WHERE counted IS NULL"
                                + " AND LEFT(scope, CHAR_LENGTH(:prefix)) = :prefix" + ofPlayer
                                + " ORDER BY playerUuid, scope",
                        Object[].class)
                .setParameter("prefix", this.prefix);
        if (player != null) query.setParameter("player", player.toString());
        return query.getResultList().stream()
                .map(row -> new OldPurse(UUID.fromString((String) row[0]), (String) row[1]))
                .toList();
    }

    private CompletableFuture<Void> merge(OldPurse old) {
        return this.transactions.run(
                "add the money of " + old.player() + " in " + old.scope(),
                session -> {
                    this.merge(session, old);
                    return null;
                },
                full -> {
                    this.logger.warning("No room for the money of " + old.player() + " in " + old.scope()
                            + ": it stays there, tried again on the next start");
                    return null;
                });
    }

    private void merge(Session session, OldPurse old) {
        // Whoever sets the mark moves the money; another server waits here until that is committed
        boolean isFirst = session.createNativeMutationQuery("UPDATE money_wallets SET counted = :now"
                                + " WHERE playerUuid = :player AND scope = :scope AND counted IS NULL")
                        .setParameter("now", Instant.now())
                        .setParameter("player", old.player().toString())
                        .setParameter("scope", old.scope())
                        .executeUpdate()
                > 0;
        if (!isFirst) return;
        long balance = Purse.wallet(old.scope()).lock(session, old.player());
        if (balance <= 0) return;
        String key = key(old);
        MoneyLog log = new MoneyLog(this.server, new PlayMode(old.scope().substring(this.prefix.length())));
        // In the log without a mark: somebody cleared the marks, the money is here already
        if (!log.add(session, null, old.player().toString(), balance, REASON, key)) return;
        this.purse.move(session, old.player(), balance);
        log.booked(session, key, null, this.purse.find(session, old.player()));
    }

    /** The name of a group can be long or have spaces, a key cannot. */
    private static String key(OldPurse old) {
        UUID scope = UUID.nameUUIDFromBytes(old.scope().getBytes(StandardCharsets.UTF_8));
        return "pocket:" + scope + ":" + old.player();
    }
}
