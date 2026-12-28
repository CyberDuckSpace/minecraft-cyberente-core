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
package de.datenente.cyberente.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcsFileTest {

    private static final NpcPlace PLACE = new NpcPlace("world", -0.5, 64, 33, 90);

    @TempDir
    Path folder;

    private NpcsFile open() {
        return new NpcsFile(Logger.getLogger(NpcsFileTest.class.getName()), this.folder, Runnable::run);
    }

    @Test
    void remembersEverything() {
        NpcsFile file = open();
        file.add("a", "server", "space", PLACE);
        file.change("a", npc -> npc.withName("<gold>Tor").withSkin("alex"));
        SavedNpc again = open().find("a").orElseThrow();
        assertEquals(new SavedNpc(1, "server", "space", "<gold>Tor", "alex", PLACE), again);
        assertFalse(Files.exists(this.folder.resolve("npcs.json.tmp")));
    }

    @Test
    void numbersAreNeverUsedAgain() {
        NpcsFile file = open();
        file.add("a", "bank", "", PLACE);
        file.add("b", "bank", "", PLACE);
        assertEquals(Optional.of("b"), file.idOf(2));
        file.remove("b");
        assertEquals(3, open().add("c", "bank", "", PLACE).number());
        assertTrue(file.idOf(2).isEmpty());
    }

    @Test
    void completesWhatWasWrittenByHand() throws IOException {
        Files.writeString(this.folder.resolve(NpcsFile.FILE_NAME), """
                {"npcs": {"a": {"number": 4, "kind": "bank", "place": {"world": "world", "x": 1, "y": 2, "z": 3}},
                          "b": {"number": 5}, "c": null}}""");
        NpcsFile file = open();
        assertEquals(1, file.all().size());
        assertEquals("", file.find("a").orElseThrow().target());
        assertEquals(5, file.add("d", "bank", "", PLACE).number());
    }

    @Test
    void writesOnlyChanges() {
        List<Runnable> writes = new ArrayList<>();
        NpcsFile file = new NpcsFile(Logger.getLogger(NpcsFileTest.class.getName()), this.folder, writes::add);
        file.add("a", "bank", "", PLACE);
        file.change("a", npc -> npc.withPlace(PLACE));
        file.change("gone", npc -> npc.withName("x"));
        assertEquals(1, writes.size());
        assertTrue(open().all().isEmpty(), "written on another thread");
        file.write();
        assertEquals(1, open().all().size(), "the last write of the stop");
    }

    @Test
    void knowsTheChunkAlsoBelowZero() {
        assertTrue(PLACE.isInChunk("world", -1, 2));
        assertFalse(PLACE.isInChunk("world", 0, 2));
        assertFalse(PLACE.isInChunk("space", -1, 2));
    }
}
