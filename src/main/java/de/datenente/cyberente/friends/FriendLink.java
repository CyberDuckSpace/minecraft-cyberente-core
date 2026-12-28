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
package de.datenente.cyberente.friends;

import de.datenente.cyberente.hibernate.SharedState;
import de.datenente.cyberente.hibernate.Transactions;
import de.datenente.cyberente.network.MessageCursor;
import de.datenente.cyberente.network.Person;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Keeps the {@link FriendBook} like the database: reads the events of all servers, this one included, and removes what is
 * too old. Runs in a {@link SharedState}.
 */
final class FriendLink implements SharedState.Reader {

    /** Receives what is new, in order. */
    @FunctionalInterface
    interface News {
        /** @param changes the book already has them */
        void tell(List<FriendEvent> events, List<RelationChange> changes);
    }

    private static final Duration TIDY_PERIOD = Duration.ofMinutes(1);

    /** Nobody needs older news, for example after the database was down. */
    private static final Duration MAX_AGE = Duration.ofSeconds(60);

    private static final int BATCH = 100;

    private final Transactions transactions;
    private final FriendTables tables;
    private final FriendChanges changes;
    private final FriendBook book;
    private final Supplier<Map<Person, Boolean>> here;
    private final News news;

    // One read at a time
    private @Nullable MessageCursor cursor;
    private boolean known;
    private long tidiedAt;

    /** @param here everybody on this server and whether others may see him, asked from a database thread */
    FriendLink(
            Transactions transactions,
            FriendTables tables,
            FriendChanges changes,
            FriendBook book,
            Supplier<Map<Person, Boolean>> here,
            News news) {
        this.transactions = transactions;
        this.tables = tables;
        this.changes = changes;
        this.book = book;
        this.here = here;
        this.news = news;
    }

    @Override
    public void read(boolean again) {
        if (again || this.cursor == null) readEverything();
        else readEvents(this.cursor);
        if (System.nanoTime() - this.tidiedAt > TIDY_PERIOD.toNanos()) tidy(this.cursor.last());
    }

    private void readEverything() {
        this.transactions.run(session -> {
            this.changes.connected(session, this.here.get());
            return null;
        });
        // The cursor first: what happens in between is read twice, not never
        MessageCursor start = new MessageCursor(this.transactions.run(this.tables::lastEvent), System::nanoTime);
        this.book.put(this.transactions.run(this.tables::allPlayers));
        List<RelationChange> changed = this.book.replaceAll(this.transactions.run(this.tables::allRelations));
        this.cursor = start;
        this.tidiedAt = System.nanoTime() - TIDY_PERIOD.toNanos() - 1;
        // At the start everything is new, but nothing has happened
        if (this.known && !changed.isEmpty()) this.news.tell(List.of(), changed);
        this.known = true;
    }

    private void readEvents(MessageCursor cursor) {
        List<FriendEvent> read =
                this.transactions.run(session -> this.tables.events(session, cursor.last(), cursor.gaps(), BATCH));
        List<FriendEvent> fresh = new ArrayList<>(read.size());
        for (FriendEvent event : read) {
            if (cursor.read(event.id())) fresh.add(event);
        }
        if (fresh.isEmpty()) return;
        List<RelationChange> changed = readAgain(fresh);
        this.news.tell(
                fresh.stream()
                        .filter(event -> event.age().compareTo(MAX_AGE) <= 0)
                        .toList(),
                changed);
    }

    private List<RelationChange> readAgain(List<FriendEvent> events) {
        Set<Pair> pairs = events.stream()
                .filter(FriendEvent::changesRelation)
                .map(event -> Pair.of(event.actor(), event.target()))
                .collect(Collectors.toSet());
        Set<UUID> players = new HashSet<>();
        for (FriendEvent event : events) {
            if (!event.changesPlayer()) continue;
            players.add(event.actor());
            if (event.target() != null) players.add(event.target());
        }
        if (!players.isEmpty()) {
            this.book.put(this.transactions.run(session -> this.tables.players(session, players)));
        }
        if (pairs.isEmpty()) return List.of();
        List<Relation> current = this.transactions.run(session -> pairs.stream()
                .flatMap(pair -> this.tables.relation(session, pair).stream())
                .toList());
        return this.book.replace(pairs, current);
    }

    private void tidy(long last) {
        this.transactions.run(session -> {
            this.changes.tidy(session);
            this.tables.removeOldEvents(session, last);
            return null;
        });
        this.tidiedAt = System.nanoTime();
    }
}
