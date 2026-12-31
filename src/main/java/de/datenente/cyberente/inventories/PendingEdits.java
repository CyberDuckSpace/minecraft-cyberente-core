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
package de.datenente.cyberente.inventories;

import de.datenente.cyberente.inventories.OpenEdit.Content;
import de.datenente.cyberente.inventories.OwedItems.Owed;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * Stores the changes for offline players. If the connection breaks while a change is sent, nobody knows whether the
 * commit arrived: the change goes out again under the same key until the database answers, so that the editor gets
 * the item exactly when the player loses it.
 *
 * <p>Every change is a file from before it is sent until the outcome is known ({@link OpenEdits}). What a stop or a crash
 * leaves behind goes out again on the next start ({@link #settle}); until then the editor gets nothing for it.
 */
final class PendingEdits {

    /** Between two attempts after a lost answer. */
    @FunctionalInterface
    interface Pause {
        void await() throws InterruptedException;
    }

    /** Nobody knows yet whether the change is stored, {@link #settle} finds out. The editor must not get anything. */
    static final class OutcomeUnknownException extends RuntimeException {
        private OutcomeUnknownException(UUID request) {
            super("Change " + request + " is still open");
        }
    }

    private static final long PAUSE_MILLIS = 5_000;
    static final Pause PAUSE = () -> Thread.sleep(PAUSE_MILLIS);

    private final OpenEdits files;
    private final OwedItems owedItems;
    /** By key of the inventories. */
    private final Function<String, EditStore> stores;

    private final EditStore ownStore;
    /** Told whose items are ready to be handed out. From a database thread. */
    private final Consumer<UUID> owedReady;

    private final Pause pause;
    private final Logger logger;

    /** Changes nobody waits for any more, by player. Changed only in the {@link PlayerQueue} of the player. */
    private final Map<UUID, List<OpenEdit>> left = new ConcurrentHashMap<>();

    PendingEdits(
            OpenEdits files,
            OwedItems owedItems,
            Function<String, EditStore> stores,
            EditStore ownStore,
            Consumer<UUID> owedReady,
            Pause pause,
            Logger logger) {
        this.files = files;
        this.owedItems = owedItems;
        this.stores = stores;
        this.ownStore = ownStore;
        this.owedReady = owedReady;
        this.pause = pause;
        this.logger = logger;
    }

    // region A new change
    /**
     * Writes the change down; {@link #add} must follow. From any thread.
     *
     * @param owed what the editor paid and wants for it
     * @throws IOException if it could not be written; it must not happen then
     */
    OpenEdit open(Content content, @Nullable Owed owed) throws IOException {
        return this.files.write(content, owed);
    }

    /**
     * Blocks until the database has answered, also across a reconnect.
     *
     * @return whether the change is stored; false if something changed since the editor looked
     * @throws DatabaseUnavailableException if nothing was sent
     * @throws OutcomeUnknownException if the database closed before the outcome was known
     */
    boolean add(OpenEdit open) {
        Content content = open.content();
        if (content == null) throw new IllegalArgumentException("Nothing to send");
        EditStore store = this.stores.apply(content.scope());
        // The answer of a stopping server does not reach the editor any more
        if (store.isClosed()) throw this.leave(open);
        boolean stored;
        try {
            // Without a connection nothing leaves the server, the outcome is known
            if (!store.isConnected()) throw new NotSentException();
            stored = this.send(store, open, content);
        } catch (OutcomeUnknownException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            this.close(open, false);
            throw ex;
        }
        this.close(open, stored);
        return stored;
    }

    private static final class NotSentException extends DatabaseUnavailableException {
        private NotSentException() {
            super("Database is not connected.");
        }
    }

    /** Anything but a lost answer on the first attempt means that the change was rolled back. */
    private boolean send(EditStore store, OpenEdit open, Content content) {
        UUID request = open.request();
        try {
            return store.addPending(content.edit(), content.seen(), request);
        } catch (DatabaseUnavailableException ex) {
            this.logger.warning("Lost the answer to change " + request + " of " + open.player()
                    + ", asking again until the database answers: " + ex.getMessage());
        }
        while (true) {
            this.pauseOrLeave(store, open);
            try {
                boolean stored = store.addPending(content.edit(), content.seen(), request);
                this.logOutcome(open, stored);
                return stored;
            } catch (DatabaseUnavailableException ex) {
                // Still unknown
            } catch (RuntimeException ex) {
                this.logger.log(Level.SEVERE, "Could not ask for change " + request + " of " + open.player(), ex);
                throw this.leave(open);
            }
        }
    }

    private void pauseOrLeave(EditStore store, OpenEdit open) {
        try {
            if (!store.isClosed()) {
                this.pause.await();
                return;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        throw this.leave(open);
    }

    private OutcomeUnknownException leave(OpenEdit open) {
        this.logger.warning("Change " + open.request() + " of " + open.player()
                + " is still open, it goes out again under the same key, on the next start at the latest");
        this.addLeft(open);
        return new OutcomeUnknownException(open.request());
    }
    // endregion

    // region What was left behind
    /** On the start, before anybody joins. */
    void restore() {
        for (OpenEdit open : this.files.readAll()) {
            this.logger.info("Change " + open.request() + " of " + open.player() + " is open since the last run");
            this.addLeft(open);
        }
    }

    private void addLeft(OpenEdit open) {
        this.left
                .computeIfAbsent(open.player(), player -> new CopyOnWriteArrayList<>())
                .add(open);
    }

    /** Players with changes that need {@link #settle}. */
    Set<UUID> waiting() {
        return Set.copyOf(this.left.keySet());
    }

    /**
     * Finds out what happened to the changes a stop or a crash left behind, and makes them if they were not made. In the
     * {@link PlayerQueue} of the player, before anything else of his copy is read or written. Whatever comes first, the
     * outcome is the same for both sides: if the items changed since the editor looked, he gets back what he paid.
     *
     * @throws DatabaseUnavailableException if the database is away; try again later then
     */
    void settle(UUID player) {
        List<OpenEdit> edits = this.left.get(player);
        if (edits == null) return;
        for (OpenEdit open : edits) {
            Owed owed = open.owed();
            // The crash came after the outcome: only the file is left. Asking again could change it
            if (owed != null && this.owedItems.isDecided(owed)) {
                this.files.delete(open);
                this.release(open);
            } else {
                try {
                    boolean stored = this.ask(open);
                    this.logOutcome(open, stored);
                    this.close(open, stored);
                    this.release(open);
                } catch (DatabaseUnavailableException ex) {
                    throw ex;
                } catch (RuntimeException ex) {
                    this.logger.log(Level.SEVERE, "Change " + open.request() + " of " + player + " stays open", ex);
                    continue;
                }
            }
            edits.remove(open);
        }
        if (edits.isEmpty()) this.left.remove(player);
    }

    private boolean ask(OpenEdit open) {
        Content content = open.content();
        EditStore store = content == null ? this.ownStore : this.stores.apply(content.scope());
        if (!store.isConnected()) throw new NotSentException();
        return content == null
                ? store.isStored(open.request())
                : store.addPending(content.edit(), content.seen(), open.request());
    }

    /** Nobody waits for the answer any more, so the editor gets his items like after a quit. */
    private void release(OpenEdit open) {
        Owed owed = open.owed();
        if (owed == null) return;
        this.owedItems.leave(owed);
        this.owedReady.accept(owed.player());
    }
    // endregion

    /** The items first: with the file gone nobody would ask again which ones the editor gets. */
    private void close(OpenEdit open, boolean stored) {
        if (open.owed() != null) this.owedItems.decide(open.owed(), stored);
        if (open.content() == null) this.files.setAside(open);
        else this.files.delete(open);
    }

    private void logOutcome(OpenEdit open, boolean stored) {
        this.logger.info(
                "Change " + open.request() + " of " + open.player() + " is " + (stored ? "stored" : "refused"));
    }
}
