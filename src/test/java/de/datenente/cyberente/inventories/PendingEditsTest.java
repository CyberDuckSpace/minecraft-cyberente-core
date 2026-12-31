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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PendingEditsTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final EditStore.Seen SEEN = new EditStore.Seen(5, 0);
    private static final InventoryEdit EDIT =
            new InventoryEdit(PLAYER, "Anna", ItemContainer.INVENTORY, InventoryEdit.CARRIED, 3, "diamond", null);

    private Store store;
    private int pauses;
    private PendingEdits edits;

    @BeforeEach
    void setUp() {
        this.store = new Store();
        this.pauses = 0;
        this.edits = new PendingEdits(this.store, () -> this.pauses++, Logger.getAnonymousLogger());
    }

    @Test
    void storesAChange() {
        assertTrue(this.edits.add(EDIT, SEEN));
        assertEquals(1, this.store.rows.size());
        assertEquals(0, this.pauses);
    }

    /** The finding: the commit arrived, its answer did not. The editor must get the item. */
    @Test
    void answerLostAfterTheCommitCountsAsStored() {
        this.store.lose(Loss.AFTER_COMMIT);
        assertTrue(this.edits.add(EDIT, SEEN));
        assertEquals(1, this.store.rows.size());
        assertEquals(2, this.store.attempts);
    }

    @Test
    void connectionLostBeforeTheCommitIsSentAgain() {
        this.store.lose(Loss.BEFORE_COMMIT);
        assertTrue(this.edits.add(EDIT, SEEN));
        assertEquals(1, this.store.rows.size());
    }

    @Test
    void asksUntilTheDatabaseIsBack() {
        this.store.lose(Loss.AFTER_COMMIT, Loss.BEFORE_COMMIT, Loss.BEFORE_COMMIT, Loss.BEFORE_COMMIT);
        assertTrue(this.edits.add(EDIT, SEEN));
        assertEquals(1, this.store.rows.size());
        assertEquals(4, this.pauses);
    }

    /** Not stored, and meanwhile another change came: the editor keeps what he gave. */
    @Test
    void changeOfAnotherAfterALostAnswerIsRefused() {
        this.store.lose(Loss.BEFORE_COMMIT);
        this.store.onLoss = () -> this.store.lastEdit = 9;
        assertFalse(this.edits.add(EDIT, SEEN));
        assertEquals(0, this.store.rows.size());
    }

    @Test
    void withoutConnectionNothingIsSent() {
        this.store.connected = false;
        assertThrows(DatabaseUnavailableException.class, () -> this.edits.add(EDIT, SEEN));
        assertEquals(0, this.store.attempts);
    }

    @Test
    void givesUpWhenTheDatabaseIsClosed() {
        this.store.lose(Loss.AFTER_COMMIT);
        this.store.onLoss = () -> this.store.closed = true;
        assertThrows(DatabaseUnavailableException.class, () -> this.edits.add(EDIT, SEEN));
        assertEquals(1, this.store.attempts);
        assertEquals(0, this.pauses);
    }

    @Test
    void givesUpWhenInterrupted() {
        this.store.lose(Loss.BEFORE_COMMIT);
        PendingEdits stopping = new PendingEdits(
                this.store,
                () -> {
                    throw new InterruptedException();
                },
                Logger.getAnonymousLogger());
        assertThrows(DatabaseUnavailableException.class, () -> stopping.add(EDIT, SEEN));
        // Clears the flag for the next test
        assertTrue(Thread.interrupted());
    }

    private enum Loss {
        BEFORE_COMMIT,
        /** The commit arrives, its answer does not. */
        AFTER_COMMIT
    }

    /** Like {@code InventoryEditDatabase}, with a connection that breaks. */
    private static final class Store implements EditStore {

        final List<UUID> rows = new ArrayList<>();
        long lastEdit;
        boolean connected = true;
        boolean closed;
        int attempts;
        /** How the next attempts break, one each. */
        final Deque<Loss> losses = new ArrayDeque<>();

        Runnable onLoss = () -> {};

        void lose(Loss... next) {
            this.losses.addAll(List.of(next));
        }

        @Override
        public boolean addPending(InventoryEdit edit, Seen seen, UUID request) {
            this.attempts++;
            Loss loss = this.losses.poll();
            if (loss == Loss.BEFORE_COMMIT) throw this.lost();
            boolean stored = this.rows.contains(request);
            if (!stored && seen.equals(new Seen(5, this.lastEdit))) {
                this.rows.add(request);
                stored = true;
            }
            if (loss == Loss.AFTER_COMMIT) throw this.lost();
            return stored;
        }

        private DatabaseUnavailableException lost() {
            this.onLoss.run();
            return new DatabaseUnavailableException("connection lost");
        }

        @Override
        public boolean isConnected() {
            return this.connected && !this.closed;
        }

        @Override
        public boolean isClosed() {
            return this.closed;
        }

        @Override
        public void saveCopy(InventoryCopy copy) {}

        @Override
        public Optional<InventoryCopy> copy(UUID player) {
            return Optional.empty();
        }

        @Override
        public List<StoredEdit> pending(UUID player) {
            return List.of();
        }

        @Override
        public void add(InventoryEdit edit, EditState state) {}

        @Override
        public void finish(Collection<Long> edits, EditState state) {}

        @Override
        public List<StoredEdit> log(UUID player, int first, int limit) {
            return List.of();
        }
    }
}
