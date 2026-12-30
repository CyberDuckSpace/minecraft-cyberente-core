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
package de.datenente.cyberente.network;

import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * Keeps this server in touch with the shared database: reports it, reads the others, sends and receives messages. All
 * work is done in {@link #run}, called often on a database thread; it never throws.
 */
final class NetworkLink {

    /** Several reports may get lost before the server counts as offline. */
    private static final Duration REPORT_PERIOD = Duration.ofSeconds(5);

    private static final Duration LIST_PERIOD = Duration.ofSeconds(2);
    private static final Duration CLEAN_UP_PERIOD = Duration.ofMinutes(1);

    /** Who was on another server within this time has switched. */
    private static final Duration SWITCH_TIME = Duration.ofMinutes(1);

    /** While the database is down. */
    private static final Duration RETRY_PERIOD = Duration.ofSeconds(5);

    /** After a crash the name is free again before this; if it is not, another server uses it. */
    private static final Duration NAME_WAIT = NetworkDatabase.OFFLINE_AFTER.plus(REPORT_PERIOD);

    /** Messages per run and direction. */
    private static final int BATCH = 50;

    private final Logger logger;
    private final NetworkSettings settings;
    private final HibernateConnection connection;
    private final NetworkDatabase database;
    private final Outbox outbox;
    private final Supplier<LocalServer> local;
    private final Consumer<List<NetworkMessage>> onMessages;
    private final Consumer<List<NetworkServer>> onServers;

    private final AtomicBoolean playersChanged = new AtomicBoolean(true);
    private final Map<UUID, Long> elsewhere = new ConcurrentHashMap<>();
    private volatile List<NetworkServer> servers = List.of();
    private volatile long listedAt;
    private volatile boolean connected;

    // Guarded by this
    private @Nullable MessageCursor cursor;
    private long reportedAt;
    private long cleanedUpAt = System.nanoTime();
    private long failedAt;
    private boolean failed;
    private long nameTakenAt;
    private boolean nameTaken;
    private boolean toldAboutName;
    private boolean stopped;

    NetworkLink(
            Logger logger,
            NetworkSettings settings,
            HibernateConnection connection,
            NetworkDatabase database,
            Outbox outbox,
            Supplier<LocalServer> local,
            Consumer<List<NetworkMessage>> onMessages,
            Consumer<List<NetworkServer>> onServers) {
        this.logger = logger;
        this.settings = settings;
        this.connection = connection;
        this.database = database;
        this.outbox = outbox;
        this.local = local;
        this.onMessages = onMessages;
        this.onServers = onServers;
    }

    // region State, from any thread
    /** All servers, by name; may be old if not {@link #isReady}. */
    List<NetworkServer> servers() {
        return this.servers;
    }

    /** Whether this server is part of the network and the list is current. */
    boolean isReady() {
        return this.connected && !isOver(this.listedAt, NetworkDatabase.OFFLINE_AFTER);
    }

    /**
     * Whether the player was on another server a moment ago; asked once per arrival. Bedrock clients do not tell it
     * themselves. Unknown for servers that do not name their players.
     */
    boolean cameFromElsewhere(UUID player) {
        Long seenAt = this.elsewhere.remove(player);
        return seenAt != null && !isOver(seenAt, SWITCH_TIME);
    }

    /** Reports the players with the next run. */
    void playersChanged() {
        this.playersChanged.set(true);
    }
    // endregion

    synchronized void run() {
        if (this.stopped || (this.failed && !isOver(this.failedAt, RETRY_PERIOD))) return;
        try {
            if (this.playersChanged.getAndSet(false) || isOver(this.reportedAt, REPORT_PERIOD)) report();
            if (this.connected && this.settings.usesMessages()) exchangeMessages();
            if (this.servers.isEmpty() || isOver(this.listedAt, LIST_PERIOD)) list();
            if (isOver(this.cleanedUpAt, CLEAN_UP_PERIOD)) cleanUp();
            if (this.failed) this.logger.info("The database of the network is back.");
            this.failed = false;
        } catch (RuntimeException ex) {
            this.playersChanged.set(true);
            this.failedAt = System.nanoTime();
            if (this.failed) return;
            this.failed = true;
            this.logger.log(Level.WARNING, "No connection to the other servers, trying again: " + ex.getMessage(), ex);
        }
    }

    /** Says goodbye; nothing is written afterwards. */
    synchronized void stop() {
        if (this.stopped) return;
        this.stopped = true;
        if (!this.connected || this.failed) return;
        this.connected = false;
        try {
            if (this.settings.usesMessages()) send();
            this.connection.inTransaction(this.database::stop);
        } catch (RuntimeException ex) {
            this.logger.warning("The other servers see this one as offline a bit later: " + ex.getMessage());
        }
    }

    // region Report
    private void report() {
        LocalServer server = this.local.get();
        boolean own = this.connection.fromTransaction(session -> this.database.report(session, server));
        this.reportedAt = System.nanoTime();
        if (own) {
            if (!this.connected) this.logger.info("Connected to the network as " + this.settings.server() + ".");
            this.nameTaken = false;
            this.toldAboutName = false;
        } else {
            tellNameTaken();
        }
        this.connected = own;
    }

    private void tellNameTaken() {
        String name = "The name " + this.settings.server() + " (network.server in CyberEnte-Core/config.json) ";
        if (!this.nameTaken) {
            this.nameTaken = true;
            this.nameTakenAt = System.nanoTime();
            this.logger.info(name + "is still in use, waiting. After a crash it is free again within "
                    + NetworkDatabase.OFFLINE_AFTER.toSeconds() + " seconds.");
        } else if (!this.toldAboutName && isOver(this.nameTakenAt, NAME_WAIT)) {
            this.toldAboutName = true;
            this.logger.warning(name + "is used by another running server. Give every server its own name; until then"
                    + " this one stays out of the network.");
        }
    }

    private void list() {
        this.servers = this.connection.fromTransaction(this.database::servers);
        this.listedAt = System.nanoTime();
        this.elsewhere.values().removeIf(seenAt -> isOver(seenAt, SWITCH_TIME));
        for (NetworkServer server : this.servers) {
            if (server.name().equals(this.settings.server())) continue;
            server.players().keySet().forEach(player -> this.elsewhere.put(player, this.listedAt));
        }
        this.onServers.accept(this.servers);
    }
    // endregion

    // region Messages
    private void exchangeMessages() {
        if (this.cursor == null) {
            this.cursor =
                    new MessageCursor(this.connection.fromTransaction(this.database::lastMessage), System::nanoTime);
        }
        send();
        receive(this.cursor);
    }

    private void send() {
        List<Outbox.Entry> entries = this.outbox.next(BATCH);
        if (entries.isEmpty()) return;
        this.connection.inTransaction(session -> this.database.send(session, entries));
        this.outbox.sent(entries);
    }

    private void receive(MessageCursor cursor) {
        List<NetworkMessage> read = this.connection.fromTransaction(
                session -> this.database.read(session, cursor.last(), cursor.gaps(), BATCH));
        List<NetworkMessage> fresh = new ArrayList<>(read.size());
        for (NetworkMessage message : read) {
            boolean isNew = cursor.read(message.id());
            if (!isNew || message.server().equals(this.settings.server())) continue;
            // This server was cut off for a while
            if (message.age().compareTo(Outbox.MAX_AGE) > 0) continue;
            if (this.settings.uses(message.kind())) fresh.add(message);
        }
        if (!fresh.isEmpty()) this.onMessages.accept(fresh);
    }

    private void cleanUp() {
        long last = this.cursor == null ? 0 : this.cursor.last();
        this.connection.inTransaction(session -> this.database.cleanUp(session, last));
        this.cleanedUpAt = System.nanoTime();
    }
    // endregion

    private static boolean isOver(long since, Duration duration) {
        return System.nanoTime() - since > duration.toNanos();
    }
}
