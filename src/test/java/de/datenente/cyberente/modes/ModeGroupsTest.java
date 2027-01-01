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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ModeGroupsTest {

    private static final PlayMode LUCKY = new PlayMode("lucky_block");

    @Test
    void withoutModesEverythingIsTheMainOne() {
        ModeGroups groups = ModeGroups.read(Map.of());
        assertEquals(PlayMode.MAIN, groups.of(null));
        assertEquals(PlayMode.MAIN, groups.of("space"));
        assertTrue(groups.problems().isEmpty());
    }

    @Test
    void aModeHasAllItsGroups() {
        ModeGroups groups = ModeGroups.read(Map.of("lucky_block", List.of("islands", "arena")));
        assertEquals(LUCKY, groups.of("islands"));
        assertEquals(LUCKY, groups.of("arena"));
        assertEquals(PlayMode.MAIN, groups.of("space"));
    }

    @Test
    void aGroupIsOnlyInOneMode() {
        Map<String, List<String>> config = new LinkedHashMap<>();
        config.put("lucky_block", List.of("islands", "islands"));
        config.put("arena", List.of("islands"));
        ModeGroups groups = ModeGroups.read(config);
        assertEquals(LUCKY, groups.of("islands"));
        assertEquals(1, groups.problems().size());
    }

    @Test
    void unusableEntriesAreLeftOut() {
        Map<String, List<String>> config = new LinkedHashMap<>();
        config.put("Lucky Block", List.of("one"));
        config.put("main", List.of("two"));
        config.put("lucky_block", List.of("default"));
        config.put("empty", null);
        config.put("nothing", Arrays.asList((String) null));
        ModeGroups groups = ModeGroups.read(config);
        for (String group : List.of("one", "two", "default")) assertEquals(PlayMode.MAIN, groups.of(group));
        assertEquals(PlayMode.MAIN, groups.of(null));
        assertEquals(4, groups.problems().size());
    }

    @Test
    void theMainModeHasTheKeysFromBefore() {
        assertEquals("", PlayMode.MAIN.suffix());
        assertEquals("/lucky_block", LUCKY.suffix());
        assertNull(PlayMode.MAIN.stored());
        assertEquals(PlayMode.MAIN, PlayMode.ofStored(null));
        assertEquals(LUCKY, PlayMode.ofStored(LUCKY.stored()));
    }

    @Test
    void anIdFitsIntoTheKey() {
        assertThrows(IllegalArgumentException.class, () -> new PlayMode("a/b"));
        assertThrows(IllegalArgumentException.class, () -> new PlayMode("a".repeat(25)));
        assertThrows(IllegalArgumentException.class, () -> new PlayMode(null));
    }
}
