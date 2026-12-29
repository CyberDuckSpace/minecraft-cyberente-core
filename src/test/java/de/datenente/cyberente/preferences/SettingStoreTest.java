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
package de.datenente.cyberente.preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SettingStoreTest {

    private static final UUID LEA = UUID.randomUUID();
    private static final Setting<Boolean> LIGHT = Setting.flag("light", true);

    private final Table table = new Table();
    private final List<Boolean> news = new ArrayList<>();

    private Server first;
    private Server second;

    /** The database, at once. */
    private static final class Table implements SettingDatabase {

        private final Map<String, SavedChoice> rows = new HashMap<>();
        private boolean connected = true;

        /** Fails although the connection seems to be there. */
        private boolean broken;

        @Override
        public boolean isConnected() {
            return this.connected;
        }

        @Override
        public CompletableFuture<Map<String, SavedChoice>> load(UUID player) {
            if (this.broken) return CompletableFuture.failedFuture(new DatabaseUnavailableException("gone"));
            return CompletableFuture.completedFuture(Map.copyOf(this.rows));
        }

        @Override
        public CompletableFuture<Void> save(UUID player, Map<String, SavedChoice> choices) {
            if (this.broken) return CompletableFuture.failedFuture(new DatabaseUnavailableException("gone"));
            choices.forEach(
                    (id, choice) -> this.rows.merge(id, choice, (old, now) -> now.isNewerThan(old) ? now : old));
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void close() {}
    }

    /** One server with its copy of the player. */
    private static final class Server {

        private final Map<NamespacedKey, Object> data = new HashMap<>();
        private final Player lea = mock(Player.class);
        private final SettingStore store;

        @SuppressWarnings("unchecked")
        private Server(Table table) {
            PersistentDataContainer container = mock(PersistentDataContainer.class);
            when(container.get(any(), any())).thenAnswer(call -> this.data.get(call.getArgument(0)));
            when(container.has(any())).thenAnswer(call -> this.data.containsKey(call.getArgument(0)));
            org.mockito.Mockito.doAnswer(call -> this.data.put(call.getArgument(0), call.getArgument(2)))
                    .when(container)
                    .set(any(), any(PersistentDataType.class), any());
            when(this.lea.getPersistentDataContainer()).thenReturn(container);
            when(this.lea.getUniqueId()).thenReturn(LEA);
            when(this.lea.isConnected()).thenReturn(true);
            TaskScheduler scheduler = mock(TaskScheduler.class);
            when(scheduler.runOn(any(), any(), any())).thenAnswer(call -> {
                call.getArgument(1, Runnable.class).run();
                return null;
            });
            this.store = new SettingStore(Logger.getLogger("test"), scheduler, table);
        }

        private void join() {
            this.store.onJoin(new PlayerJoinEvent(this.lea, Component.empty()));
        }
    }

    @BeforeEach
    void start() {
        this.first = new Server(this.table);
        this.second = new Server(this.table);
        this.first.store.add(LIGHT);
        this.second.store.add(LIGHT, player -> this.news.add(LIGHT.of(player)));
    }

    @Test
    void isNotSetAtFirst() {
        this.first.join();
        assertTrue(LIGHT.chosen(this.first.lea).isEmpty());
        assertTrue(LIGHT.of(this.first.lea));
        assertTrue(this.table.rows.isEmpty());
    }

    @Test
    void aChoiceCountsOnAllServers() {
        this.first.store.choose(this.first.lea, LIGHT, false);
        this.second.join();
        assertFalse(LIGHT.of(this.second.lea));
        assertEquals(List.of(false), this.news);
        this.second.join();
        assertEquals(1, this.news.size(), "nothing has changed");
    }

    @Test
    void takingAChoiceBackCountsToo() {
        this.first.store.choose(this.first.lea, LIGHT, false);
        this.second.join();
        this.second.store.reset(this.second.lea, LIGHT);
        this.first.join();
        assertTrue(LIGHT.chosen(this.first.lea).isEmpty());
    }

    @Test
    void worksWithoutTheDatabaseAndSavesLater() {
        this.table.connected = false;
        this.first.join();
        this.first.store.choose(this.first.lea, LIGHT, false);
        assertFalse(LIGHT.of(this.first.lea));
        this.first.store.retry();
        assertTrue(this.table.rows.isEmpty());

        this.table.connected = true;
        this.first.store.retry();
        this.second.join();
        assertFalse(LIGHT.of(this.second.lea));
    }

    @Test
    void triesAgainAfterAFailure() {
        this.table.broken = true;
        this.first.store.choose(this.first.lea, LIGHT, false);
        this.table.broken = false;
        this.first.store.retry();
        assertEquals("false", this.table.rows.get("light").value());
    }

    @Test
    void theNewestChoiceWins() {
        this.table.connected = false;
        this.first.store.choose(this.first.lea, LIGHT, false);
        this.table.connected = true;
        // Later, on the other server
        long later = LIGHT.here(this.first.lea).changedAt() + 1000;
        this.table.rows.put("light", new SavedChoice(later, "true"));
        this.first.store.retry();
        assertTrue(LIGHT.of(this.first.lea));
        assertEquals("true", this.table.rows.get("light").value());
    }

    @Test
    void anOldValueIsTakenOverOnce() {
        Setting<String> color = Setting.text("color", "white")
                .takenFrom(player -> Optional.ofNullable(player == this.first.lea ? "red" : "blue"));
        this.first.store.add(color);
        this.second.store.add(color);
        assertEquals("red", color.of(this.first.lea), "also before the database has answered");
        this.first.join();
        assertEquals("red", this.table.rows.get("color").value());
        // The first server counts, the old value of the other one does not come back
        this.second.join();
        assertEquals("red", color.of(this.second.lea));
        this.second.store.reset(this.second.lea, color);
        this.second.join();
        this.first.join();
        assertEquals("white", color.of(this.first.lea));
    }

    @Test
    void settingsHaveToBeAddedOnce() {
        assertThrows(IllegalArgumentException.class, () -> this.first.store.add(Setting.flag("light", false)));
        assertThrows(
                IllegalArgumentException.class,
                () -> this.first.store.choose(this.first.lea, Setting.flag("dark", false), true));
        assertThrows(IllegalArgumentException.class, () -> Setting.flag("Light", true));
    }

    @Test
    void textsSurviveTheWayThroughTheFile() {
        for (SavedChoice choice :
                List.of(new SavedChoice(5, "a=b"), new SavedChoice(5, ""), new SavedChoice(0, null))) {
            assertEquals(choice, SavedChoice.parse(choice.toText()).orElseThrow());
        }
        assertTrue(SavedChoice.parse("chat").isEmpty());
        assertTrue(SavedChoice.parse(null).isEmpty());
    }
}
