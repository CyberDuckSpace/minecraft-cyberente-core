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
package de.datenente.cyberente.modes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayModesTest {

    private static final Logger LOGGER = Logger.getLogger(PlayModesTest.class.getName());

    @TempDir
    Path folder;

    private WorldsConfig worlds;
    private PlayModes modes;

    @BeforeEach
    void restart() {
        this.worlds = new WorldsConfig(LOGGER, this.folder, WorldTypes.bundled());
        this.modes = new PlayModes(LOGGER, Messages.bundled(LOGGER));
        this.modes.start(this.worlds);
    }

    private PlayMode lucky() {
        return this.modes.register("lucky_block", "Lucky Block", List.of("islands"));
    }

    @Test
    void withoutModesEveryWorldIsInTheMainOne() {
        this.worlds.addWorldGroup("space", "moon");
        assertEquals(PlayMode.MAIN, this.modes.ofWorld("moon"));
        assertEquals(PlayMode.MAIN, this.modes.ofWorld("nowhere"));
        assertEquals(PlayMode.MAIN, this.modes.of(UUID.randomUUID()));
        assertEquals(List.of(PlayMode.MAIN), this.modes.all());
        assertEquals("Hauptspiel", this.modes.name(PlayMode.MAIN));
        assertFalse(this.modes.isSplit());
        lucky();
        assertTrue(this.modes.isSplit());
    }

    @Test
    void aPluginNamesTheMainMode() {
        this.modes.nameMain("Space");
        assertEquals("Space", this.modes.name(PlayMode.MAIN));
        assertEquals("Lucky Block", this.modes.name(lucky()));
        assertEquals(PlayMode.MAIN, this.modes.ofWorld("moon"));
    }

    @Test
    void aRegisteredModeStaysInTheFile() throws IOException {
        PlayMode lucky = lucky();
        assertEquals(lucky, this.modes.ofWorld("islands"));
        assertEquals("lucky_block", this.worlds.getWorldGroupKey("islands"));
        assertEquals("Lucky Block", this.modes.name(lucky));
        restart();
        assertEquals(lucky, this.modes.ofWorld("islands"), "only known from the file");
        String before = Files.readString(this.folder.resolve(WorldsConfig.FILE_NAME));
        lucky();
        assertEquals(before, Files.readString(this.folder.resolve(WorldsConfig.FILE_NAME)));
        assertEquals(List.of(PlayMode.MAIN, lucky), this.modes.all());
    }

    @Test
    void aWorldLeavesTheGroupOfAnotherMode() {
        this.worlds.addWorldGroup("space", "moon");
        this.worlds.addWorldGroup("space", "islands");
        PlayMode lucky = lucky();
        assertEquals(lucky, this.modes.ofWorld("islands"));
        assertEquals(List.of("moon"), this.worlds.getWorldGroup("space"));
        assertEquals(PlayMode.MAIN, this.modes.ofWorld("moon"));
    }

    @Test
    void theGroupsOfAnAdminAreUsed() {
        this.worlds.addMode("lucky_block", "sky");
        this.worlds.addWorldGroup("sky", "islands");
        restart();
        assertEquals(new PlayMode("lucky_block"), lucky());
        assertEquals("sky", this.worlds.getWorldGroupKey("islands"));
        assertFalse(this.worlds.hasWorldGroup("lucky_block"));
    }

    @Test
    void aGroupOfAnotherModeIsNotTaken() {
        this.worlds.addMode("arena", "lucky_block");
        restart();
        assertThrows(IllegalStateException.class, this::lucky);
        assertThrows(IllegalArgumentException.class, () -> this.modes.register("main", "Haupt", List.of("islands")));
        assertTrue(this.worlds.getWorldGroups().isEmpty());
    }
}
