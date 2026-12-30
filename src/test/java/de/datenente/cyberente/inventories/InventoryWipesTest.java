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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InventoryWipesTest {

    private static final GroupItems ITEMS = new GroupItems("items", 3, 0.5f);

    private final UUID one = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final Logger logger = Logger.getAnonymousLogger();
    private long now = 1000;

    @TempDir
    Path folder;

    @BeforeEach
    void quiet() {
        this.logger.setLevel(Level.OFF);
    }

    private InventoryWipes wipes() {
        return new InventoryWipes(this.folder, () -> this.now, this.logger);
    }

    @Test
    void onlyOlderItemsAreGone() throws IOException {
        InventoryWipes wipes = wipes();
        assertFalse(wipes.isOld(this.one, 1), "nobody was emptied yet");
        wipes.add(this.one);
        Snapshot loaded = new Snapshot(
                Map.of(
                        "old", new Slot.Stored(ITEMS, 1000),
                        "new", new Slot.Stored(ITEMS, 1001),
                        "broken", new Slot.Unreadable()),
                true,
                null);
        Map<String, Slot> slots = wipes.hideOld(this.one, loaded).slots();
        assertEquals(new Slot.Empty(1000), slots.get("old"));
        assertEquals(new Slot.Stored(ITEMS, 1001), slots.get("new"));
        assertInstanceOf(Slot.Unreadable.class, slots.get("broken"));
        assertEquals(loaded, wipes.hideOld(this.other, loaded), "nobody else");
    }

    @Test
    void itIsStillKnownAfterARestart() throws IOException {
        wipes().add(this.one);
        this.now = 2000;
        wipes().add(this.other);
        assertEquals(1000, wipes().last(this.one));
        assertEquals(2000, wipes().last(this.other));
        this.now = 3000;
        wipes().add(null);
        assertEquals(3000, wipes().last(this.one));
        assertEquals(3000, wipes().last(UUID.randomUUID()));
    }

    @Test
    void aBrokenFileEmptiesNobodyAndStays() throws IOException {
        Path file = this.folder.resolve(InventoryWipes.FILE_NAME);
        Files.writeString(file, "{\"all\": 5");
        InventoryWipes wipes = wipes();
        assertEquals(0, wipes.last(this.one));
        assertThrows(IOException.class, () -> wipes.add(null));
        assertEquals("{\"all\": 5", Files.readString(file));
    }

    @Test
    void changesFromBeforeAreOldToo() throws IOException {
        this.now = System.currentTimeMillis();
        InventoryWipes wipes = wipes();
        wipes.add(null);
        assertTrue(wipes.isOld(this.one, LocalDateTime.now().minusMinutes(1)));
        assertFalse(wipes.isOld(this.one, LocalDateTime.now().plusMinutes(1)));
    }

    /** The next write has to replace the row that no longer counts. */
    @Test
    void theVersionOfOldItemsStaysKnown() {
        PlayerSlots slots = new PlayerSlots();
        slots.left(new InventoryWrite(this.one, "space", ITEMS, 0, 900));
        slots.emptyUntil(1000);
        assertInstanceOf(Slot.Empty.class, slots.find("space"));
        assertEquals(900, slots.version("space"));
    }
}
