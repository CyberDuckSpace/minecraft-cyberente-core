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

import de.datenente.cyberente.inventories.OpenEdit.Content;
import de.datenente.cyberente.inventories.OwedItems.Owed;
import de.datenente.cyberente.inventories.PendingEdits.OutcomeUnknownException;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PendingEditsTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final UUID EDITOR = UUID.randomUUID();
    private static final String SCOPE = "server:test";
    private static final EditStore.Seen SEEN = new EditStore.Seen(5, 0);
    /** Stands for an item in the files. */
    private static final String SECRET = "SECRETDIAMOND";

    private static final String BOTH = "{\"paid\":\"dirt\",\"gained\":\"" + SECRET + "\"}";
    private static final String PAID = "{\"items\":\"dirt\"}";
    private static final String GAINED = "{\"items\":\"" + SECRET + "\"}";

    @TempDir
    private Path folder;

    private final Logger logger = Logger.getAnonymousLogger();
    private final List<String> logged = new ArrayList<>();
    private final List<UUID> ready = new ArrayList<>();
    private Store store;
    private int pauses;
    private OwedItems owedItems;
    private PendingEdits edits;

    @BeforeEach
    void setUp() {
        this.logger.setUseParentHandlers(false);
        this.logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord log) {
                PendingEditsTest.this.logged.add(log.getMessage() + " " + log.getThrown());
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        });
        this.store = new Store();
        this.pauses = 0;
        this.edits = started(() -> this.pauses++);
    }

    // region Helpers
    /** The server starts with what is on the disk. */
    private PendingEdits started(PendingEdits.Pause pause) {
        this.owedItems = new OwedItems(this.folder, this.logger);
        PendingEdits started = new PendingEdits(
                new OpenEdits(this.folder, this.owedItems, this.logger),
                this.owedItems,
                scope -> {
                    assertEquals(SCOPE, scope);
                    return this.store;
                },
                this.store,
                this.ready::add,
                pause,
                this.logger);
        started.restore();
        return started;
    }

    private void restart() {
        this.store.closed = false;
        this.store.onLoss = () -> {};
        this.edits = started(() -> this.pauses++);
    }

    private static Content content(int slot) {
        InventoryEdit edit =
                new InventoryEdit(PLAYER, "Anna", ItemContainer.INVENTORY, InventoryEdit.CARRIED, slot, SECRET, null);
        return new Content(SCOPE, edit, SEEN);
    }

    private OpenEdit opened(int slot) throws IOException {
        Path file = this.folder.resolve("owed").resolve(EDITOR + "." + slot + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, BOTH);
        return this.edits.open(content(slot), new Owed(file, EDITOR));
    }

    private boolean add() throws IOException {
        return this.edits.add(opened(3));
    }

    /** The server stops while the answer is missing. */
    private void stopWhileAsking(Loss loss) throws IOException {
        this.store.lose(loss);
        this.store.onLoss = () -> this.store.closed = true;
        assertThrows(OutcomeUnknownException.class, this::add);
        assertEquals(BOTH, owed(3), "nobody knows yet what the editor gets");
        assertEquals(1, files("edits").size());
    }

    private List<Path> files(String kind) throws IOException {
        Path of = this.folder.resolve(kind);
        if (Files.notExists(of)) return List.of();
        try (Stream<Path> found = Files.list(of)) {
            return found.toList();
        }
    }

    private String owed(int slot) throws IOException {
        Path file = this.folder.resolve("owed").resolve(EDITOR + "." + slot + ".json");
        return Files.exists(file) ? Files.readString(file) : "nothing";
    }

    /** Known, and nothing is left of it. */
    private void settled(String owed) throws IOException {
        assertEquals(owed, owed(3));
        assertEquals(List.of(), files("edits"));
        assertEquals(Set.of(), this.edits.waiting());
    }
    // endregion

    // region While the server runs
    @Test
    void storesAChange() throws IOException {
        assertTrue(add());
        assertEquals(1, this.store.rows.size());
        assertEquals(0, this.pauses);
        settled(GAINED);
    }

    /** So a crash at any moment finds it. */
    @Test
    void theChangeIsOnTheDiskBeforeItIsSent() throws IOException {
        List<Integer> there = new ArrayList<>();
        this.store.onSend = () -> {
            try {
                there.add(files("edits").size());
            } catch (IOException ex) {
                throw new AssertionError(ex);
            }
        };
        add();
        assertEquals(List.of(1), there);
    }

    /** The finding: the commit arrived, its answer did not. The editor must get the item. */
    @Test
    void answerLostAfterTheCommitCountsAsStored() throws IOException {
        this.store.lose(Loss.AFTER_COMMIT);
        assertTrue(add());
        assertEquals(1, this.store.rows.size());
        assertEquals(2, this.store.attempts);
        settled(GAINED);
    }

    @Test
    void connectionLostBeforeTheCommitIsSentAgain() throws IOException {
        this.store.lose(Loss.BEFORE_COMMIT);
        assertTrue(add());
        assertEquals(1, this.store.rows.size());
    }

    @Test
    void asksUntilTheDatabaseIsBack() throws IOException {
        this.store.lose(Loss.AFTER_COMMIT, Loss.BEFORE_COMMIT, Loss.BEFORE_COMMIT, Loss.BEFORE_COMMIT);
        assertTrue(add());
        assertEquals(1, this.store.rows.size());
        assertEquals(4, this.pauses);
    }

    /** Not stored, and meanwhile another change came: the editor keeps what he gave. */
    @Test
    void changeOfAnotherAfterALostAnswerIsRefused() throws IOException {
        this.store.lose(Loss.BEFORE_COMMIT);
        this.store.onLoss = () -> this.store.lastEdit = 9;
        assertFalse(add());
        assertEquals(0, this.store.rows.size());
        settled(PAID);
    }

    @Test
    void withoutConnectionNothingIsSent() throws IOException {
        this.store.connected = false;
        assertThrows(DatabaseUnavailableException.class, this::add);
        assertEquals(0, this.store.attempts);
        settled(PAID);
    }
    // endregion

    // region Stop and crash
    @Test
    void aStopAfterTheCommitGivesTheEditorTheItemOnTheNextStart() throws IOException {
        stopWhileAsking(Loss.AFTER_COMMIT);
        assertEquals(0, this.pauses);
        restart();
        assertEquals(Set.of(PLAYER), this.edits.waiting());
        this.edits.settle(PLAYER);
        assertEquals(1, this.store.rows.size());
        assertEquals(List.of(EDITOR), this.ready);
        settled(GAINED);
    }

    @Test
    void aStopBeforeTheCommitMakesTheChangeOnTheNextStart() throws IOException {
        stopWhileAsking(Loss.BEFORE_COMMIT);
        assertEquals(0, this.store.rows.size());
        restart();
        this.edits.settle(PLAYER);
        assertEquals(1, this.store.rows.size());
        settled(GAINED);
    }

    /** For example because the player joined first. */
    @Test
    void whatChangedMeanwhileGivesTheEditorHisItemsBack() throws IOException {
        stopWhileAsking(Loss.BEFORE_COMMIT);
        this.store.lastEdit = 9;
        restart();
        this.edits.settle(PLAYER);
        assertEquals(0, this.store.rows.size());
        assertEquals(List.of(EDITOR), this.ready);
        settled(PAID);
    }

    @Test
    void anInterruptedChangeStaysOpen() throws IOException {
        this.store.lose(Loss.BEFORE_COMMIT);
        this.edits = started(() -> {
            throw new InterruptedException();
        });
        assertThrows(OutcomeUnknownException.class, this::add);
        // Clears the flag for the next test
        assertTrue(Thread.interrupted());
        assertEquals(BOTH, owed(3));
        assertEquals(1, files("edits").size());
    }

    /** It was still in the queue: not sent, but nobody can tell the editor. */
    @Test
    void aChangeThatWasNotSentBeforeTheStopFollows() throws IOException {
        this.store.closed = true;
        assertThrows(OutcomeUnknownException.class, this::add);
        assertEquals(0, this.store.attempts);
        restart();
        this.edits.settle(PLAYER);
        assertEquals(1, this.store.rows.size());
        settled(GAINED);
    }

    @Test
    void theItemsWaitUntilTheChangeIsKnown() throws IOException {
        stopWhileAsking(Loss.AFTER_COMMIT);
        restart();
        this.store.connected = false;
        for (int attempt = 0; attempt < 3; attempt++) {
            assertThrows(DatabaseUnavailableException.class, () -> this.edits.settle(PLAYER));
        }
        assertEquals(List.of(), this.ready);
        assertEquals(BOTH, owed(3));
        // Also over another restart
        restart();
        assertEquals(Set.of(PLAYER), this.edits.waiting());
        this.store.connected = true;
        this.edits.settle(PLAYER);
        assertEquals(1, this.store.rows.size());
        settled(GAINED);
    }

    /** Asked again, it could be made now although the editor got his items back. */
    @Test
    void aCrashAfterTheOutcomeDoesNotAskAgain() throws IOException {
        for (String known : List.of(PAID, "nothing")) {
            opened(3);
            Path owed = files("owed").getFirst();
            if (known.equals(PAID)) Files.writeString(owed, PAID);
            else Files.delete(owed);
            restart();
            this.edits.settle(PLAYER);
            assertEquals(0, this.store.attempts);
            settled(known);
        }
    }

    @Test
    void changesGoOutInTheOrderTheyCame() throws IOException {
        for (int slot = 12; slot > 0; slot--) opened(slot);
        restart();
        this.edits.settle(PLAYER);
        assertEquals(List.of(12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1), this.store.sent);
    }

    @Test
    void aBrokenFileIsKeptAndTheDatabaseDecides() throws IOException {
        for (boolean committed : new boolean[] {true, false}) {
            for (String broken : List.of("", "[\"" + SECRET + "\"]", "{\"before\":\"" + SECRET + "\"}")) {
                OpenEdit open = opened(3);
                Files.writeString(open.file(), broken);
                if (committed) this.store.rows.add(open.request());
                restart();
                this.edits.settle(PLAYER);
                settled(committed ? GAINED : PAID);
                assertEquals(0, this.store.attempts);
                assertTrue(files("conflicts").stream()
                        .anyMatch(file -> file.toString()
                                .endsWith(open.file().getFileName().toString())));
            }
        }
    }

    @Test
    void filesOfOthersDoNotKeepTheServerFromStarting() throws IOException {
        Path edit = opened(3).file();
        String name = edit.getFileName().toString();
        for (String other :
                List.of("notes.json", name.replace(".3.json", ".x.json"), name.replace(".3.json", ".json"))) {
            Files.writeString(edit.resolveSibling(other), "{}");
        }
        restart();
        assertEquals(Set.of(PLAYER), this.edits.waiting());
        this.edits.settle(PLAYER);
        assertEquals(1, this.store.rows.size());
    }

    @Test
    void theItemsAreNeverLogged() throws IOException {
        aBrokenFileIsKeptAndTheDatabaseDecides();
        stopWhileAsking(Loss.AFTER_COMMIT);
        restart();
        this.edits.settle(PLAYER);
        assertFalse(this.logged.isEmpty());
        assertEquals(
                List.of(),
                this.logged.stream().filter(line -> line.contains(SECRET)).toList());
    }
    // endregion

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
        Runnable onSend = () -> {};
        /** Slots of all attempts. */
        final List<Integer> sent = new ArrayList<>();

        void lose(Loss... next) {
            this.losses.addAll(List.of(next));
        }

        @Override
        public boolean addPending(InventoryEdit edit, Seen seen, UUID request) {
            this.attempts++;
            this.sent.add(edit.slot());
            this.onSend.run();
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
        public boolean isStored(UUID request) {
            return this.rows.contains(request);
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
