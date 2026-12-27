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
package de.datenente.cyberente.party;

import de.datenente.cyberente.network.MessageCursor;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Keeps the {@link PartyBook} like the database: reads the events of all servers, this one included, and removes what is
 * too old. All work is done in {@link #run}, on a database thread: often by a timer and after every change made here. It
 * never throws.
 */
final class PartyLink {

    /** Receives what is new, in order. */
    @FunctionalInterface
    interface News {
        /** @param changes the parties that changed, by id; the book already has them */
        void tell(List<PartyEvent> events, Map<UUID, PartyChange> changes);
    }

    private static final Duration TIDY_PERIOD = Duration.ofSeconds(5);
    private static final Duration SEEN_PERIOD = Duration.ofMinutes(1);

    /** While the database is down. */
    private static final Duration RETRY_PERIOD = Duration.ofSeconds(5);

    /**
     * After a start or without the database nobody could tell who is online: the other servers get this long to do it
     * before players are removed for being offline.
     */
    private static final Duration SEEN_WAIT = SEEN_PERIOD.multipliedBy(3);

    /** Nobody needs older news, for example after the database was down. */
    private static final Duration MAX_AGE = Duration.ofSeconds(60);

    private static final int BATCH = 100;

    private final Logger logger;
    private final PartyTransactions transactions;
    private final PartyTables tables;
    private final PartyChanges changes;
    private final PartyBook book;
    private final Supplier<Collection<UUID>> online;
    private final News news;

    private volatile boolean ready;

    // Guarded by this
    private @Nullable MessageCursor cursor;
    private boolean known;
    private long connectedAt;
    private long tidiedAt;
    private long seenAt;
    private long failedAt;
    private boolean failed;
    private boolean stopped;

    /** @param online players on all servers, asked from a database thread */
    PartyLink(
            Logger logger,
            PartyTransactions transactions,
            PartyTables tables,
            PartyChanges changes,
            PartyBook book,
            Supplier<Collection<UUID>> online,
            News news) {
        this.logger = logger;
        this.transactions = transactions;
        this.tables = tables;
        this.changes = changes;
        this.book = book;
        this.online = online;
        this.news = news;
    }

    /** Whether the book is current. */
    boolean isReady() {
        return this.ready;
    }

    synchronized void run() {
        if (this.stopped || (this.failed && !isOver(this.failedAt, RETRY_PERIOD))) return;
        try {
            if (this.cursor == null) readEverything();
            else readEvents(this.cursor);
            if (isOver(this.seenAt, SEEN_PERIOD)) tellWhoIsOnline();
            if (isOver(this.tidiedAt, TIDY_PERIOD)) tidy();
            if (this.failed) this.logger.info("The database of the parties is back.");
            this.failed = false;
            this.ready = true;
        } catch (RuntimeException ex) {
            fail(ex);
        }
    }

    synchronized void stop() {
        this.stopped = true;
        this.ready = false;
    }

    private void fail(RuntimeException ex) {
        this.failedAt = System.nanoTime();
        this.ready = false;
        // Something may have been missed: starts with everything again
        this.cursor = null;
        if (this.failed) return;
        this.failed = true;
        // The connection logs the rest itself
        if (ex instanceof DatabaseUnavailableException) {
            this.logger.warning("Parties do not work until the database is there: " + ex.getMessage());
        } else {
            this.logger.log(Level.WARNING, "Parties do not work, trying again: " + ex.getMessage(), ex);
        }
    }

    // region Read
    private void readEverything() {
        // The cursor first: what happens in between is read twice, not never
        MessageCursor start = new MessageCursor(this.transactions.run(this.tables::lastEvent), System::nanoTime);
        Map<UUID, PartyChange> changed = this.book.replaceAll(this.transactions.run(this.tables::readAll));
        this.cursor = start;
        this.connectedAt = System.nanoTime();
        this.seenAt = this.connectedAt - SEEN_PERIOD.toNanos() - 1;
        this.tidiedAt = this.connectedAt;
        // At the start everything is new, but nothing has happened
        if (this.known && !changed.isEmpty()) this.news.tell(List.of(), changed);
        this.known = true;
    }

    private void readEvents(MessageCursor cursor) {
        List<PartyEvent> read =
                this.transactions.run(session -> this.tables.events(session, cursor.last(), cursor.gaps(), BATCH));
        List<PartyEvent> fresh = new ArrayList<>(read.size());
        for (PartyEvent event : read) {
            if (cursor.read(event.id())) fresh.add(event);
        }
        if (fresh.isEmpty()) return;
        Set<UUID> ids = fresh.stream()
                .filter(PartyEvent::changesParty)
                .map(PartyEvent::party)
                .collect(Collectors.toSet());
        List<PartyState> current =
                ids.isEmpty() ? List.of() : this.transactions.run(session -> this.tables.read(session, ids));
        Map<UUID, PartyChange> changed = this.book.replace(ids, current);
        this.news.tell(
                fresh.stream()
                        .filter(event -> event.age().compareTo(MAX_AGE) <= 0)
                        .toList(),
                changed);
    }
    // endregion

    // region Tidy
    private void tellWhoIsOnline() {
        Set<UUID> players = new HashSet<>(this.online.get());
        players.retainAll(this.book.players());
        if (!players.isEmpty()) {
            this.transactions.run(session -> {
                this.tables.seen(session, players);
                return null;
            });
        }
        this.seenAt = System.nanoTime();
    }

    private void tidy() {
        boolean removeOffline = isOver(this.connectedAt, SEEN_WAIT);
        Set<UUID> parties = new HashSet<>(this.transactions.run(this.tables::partiesWithOldInvites));
        if (removeOffline) parties.addAll(this.transactions.run(this.tables::partiesWithOffline));
        for (UUID party : parties) {
            this.transactions.run(session -> {
                this.changes.tidy(session, party, removeOffline);
                return null;
            });
        }
        long last = this.cursor == null ? 0 : this.cursor.last();
        this.transactions.run(session -> {
            this.tables.removeOldEvents(session, last);
            return null;
        });
        this.tidiedAt = System.nanoTime();
    }
    // endregion

    private static boolean isOver(long since, Duration duration) {
        return System.nanoTime() - since > duration.toNanos();
    }
}
