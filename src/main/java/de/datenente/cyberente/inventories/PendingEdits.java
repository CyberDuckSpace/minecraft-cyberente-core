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

import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Stores the changes for offline players. If the connection breaks while a change is sent, nobody knows whether the
 * commit arrived: the change goes out again under the same key until the database answers, so that the editor gets
 * the item exactly when the player loses it.
 */
final class PendingEdits {

    /** Between two attempts after a lost answer. */
    @FunctionalInterface
    interface Pause {
        void await() throws InterruptedException;
    }

    private static final long PAUSE_MILLIS = 5_000;
    static final Pause PAUSE = () -> Thread.sleep(PAUSE_MILLIS);

    private final EditStore store;
    private final Pause pause;
    private final Logger logger;

    PendingEdits(EditStore store, Pause pause, Logger logger) {
        this.store = store;
        this.pause = pause;
        this.logger = logger;
    }

    /**
     * Blocks until the database has answered, also across a reconnect.
     *
     * @return whether the change is stored; false if something changed since {@code seen}
     * @throws DatabaseUnavailableException if nothing was sent, or the database closed before the outcome was known
     */
    boolean add(InventoryEdit edit, EditStore.Seen seen) {
        // Without a connection nothing leaves the server, the outcome is known
        if (!this.store.isConnected()) throw new DatabaseUnavailableException("Database is not connected.");
        UUID request = UUID.randomUUID();
        try {
            return this.store.addPending(edit, seen, request);
        } catch (DatabaseUnavailableException ex) {
            this.logger.warning("Lost the answer to change " + request + " of " + edit.player()
                    + ", asking again until the database answers: " + ex.getMessage());
        }
        while (true) {
            this.pauseOrGiveUp(edit, request);
            try {
                boolean stored = this.store.addPending(edit, seen, request);
                this.logger.info(
                        "Change " + request + " of " + edit.player() + " is " + (stored ? "stored" : "refused"));
                return stored;
            } catch (DatabaseUnavailableException ex) {
                // Still unknown
            }
        }
    }

    private void pauseOrGiveUp(InventoryEdit edit, UUID request) {
        try {
            if (!this.store.isClosed()) {
                this.pause.await();
                return;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        this.logger.severe("Stopped before the database said whether change " + request + " of " + edit.player()
                + " was stored (inventory_edits.request). If it was, it follows on the next join although "
                + edit.editor() + " was told it failed: check slot " + edit.slot() + ".");
        throw new DatabaseUnavailableException("Database is closed.");
    }
}
