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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * Remembers when all inventories, or those of a player, were emptied: everything older counts as empty, wherever it is stored.
 * So nobody has to be online for it, and nothing old comes back from the journal or while the database is down. In
 * {@code inventory/wipes.json}. From any thread.
 */
final class InventoryWipes {

    static final String FILE_NAME = "wipes.json";

    private static final String ALL = "all";
    private static final String PLAYERS = "players";

    private record Times(long all, Map<UUID, Long> players) {}

    private final Path file;
    private final LongSupplier clock;

    /** Null if the file is broken: it must not be overwritten then. */
    private volatile @Nullable Times times;

    InventoryWipes(Path inventoryFolder, LongSupplier clock, Logger logger) {
        this.file = inventoryFolder.resolve(FILE_NAME);
        this.clock = clock;
        try {
            this.times = read();
        } catch (IOException | RuntimeException ex) {
            logger.log(
                    Level.SEVERE, "Unreadable " + this.file + ", please repair it: nobody is emptied until then", ex);
        }
    }

    private Times read() throws IOException {
        if (Files.notExists(this.file)) return new Times(0, Map.of());
        JsonObject json = InventoryJson.read(this.file);
        Map<UUID, Long> players = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry :
                json.getAsJsonObject(PLAYERS).entrySet()) {
            players.put(UUID.fromString(entry.getKey()), entry.getValue().getAsLong());
        }
        return new Times(json.get(ALL).getAsLong(), Map.copyOf(players));
    }

    /**
     * From now on everything is old.
     *
     * @param player null for everybody
     * @throws IOException if it could not be saved; nothing changed then
     */
    synchronized void add(@Nullable UUID player) throws IOException {
        Times before = this.times;
        if (before == null) throw new IOException("Broken file " + this.file);
        long now = this.clock.getAsLong();
        Times after;
        if (player == null) {
            after = new Times(now, Map.of());
        } else {
            Map<UUID, Long> players = new HashMap<>(before.players());
            players.put(player, now);
            after = new Times(before.all(), Map.copyOf(players));
        }
        JsonObject json = new JsonObject();
        json.addProperty(ALL, after.all());
        JsonObject players = new JsonObject();
        after.players().forEach((uuid, time) -> players.addProperty(uuid.toString(), time));
        json.add(PLAYERS, players);
        InventoryJson.save(this.file, json);
        this.times = after;
    }

    /** When the items of a player were emptied last (milliseconds), 0 for never. */
    long last(UUID player) {
        Times known = this.times;
        return known == null ? 0 : Math.max(known.all(), known.players().getOrDefault(player, 0L));
    }

    /** @param time when something was stored, also the version of a write */
    boolean isOld(UUID player, long time) {
        return time <= last(player);
    }

    boolean isOld(UUID player, LocalDateTime time) {
        return isOld(player, time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
    }

    /** What was loaded, without the old items. */
    Snapshot hideOld(UUID player, Snapshot loaded) {
        Map<String, Slot> slots = new HashMap<>();
        loaded.slots().forEach((group, slot) -> slots.put(group, slot.emptyUntil(last(player))));
        return new Snapshot(slots, loaded.complete(), loaded.lastLeft());
    }
}
