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
package de.datenente.cyberente.whitelist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.network.Person;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SnapshotTest {

    private static final UUID LISTED = UUID.randomUUID();
    private static final UUID REMOVED = UUID.randomUUID();
    private static final UUID GUEST = UUID.randomUUID();

    private static Snapshot list(boolean enabled) {
        return new Snapshot(enabled, List.of(new Person(LISTED, "Anna")), Set.of(REMOVED));
    }

    @Test
    void onlyRemovedPlayersMustLeave() {
        assertTrue(list(true).mustLeave(REMOVED));
        assertFalse(list(true).mustLeave(LISTED));
        assertFalse(list(true).mustLeave(GUEST), "may stay until he leaves");
        assertFalse(list(false).mustLeave(REMOVED), "the list is off");
    }

    @Test
    void pagesAlwaysExist() {
        assertEquals(1, WhitelistPage.pages(0));
        assertEquals(1, WhitelistPage.pages(WhitelistPage.SIZE));
        assertEquals(2, WhitelistPage.pages(WhitelistPage.SIZE + 1));
        assertEquals(2, WhitelistPage.nearest(9, 2));
        assertEquals(1, WhitelistPage.nearest(-3, 2));
    }

    @Test
    void namesOfBedrockAreNoJavaNames() {
        assertTrue(AccountSearch.isJavaName("Anna_1"));
        assertFalse(AccountSearch.isJavaName(".Anna"));
        assertFalse(AccountSearch.isJavaName("Anna B"));
        assertFalse(AccountSearch.isJavaName("seventeen_letters"));
    }

    @Test
    void theGamertagHasNoPrefixAndSpaces() {
        assertEquals("Anna B", FloodgateSearch.gamertag(".Anna_B", "."));
        assertEquals("Anna B", FloodgateSearch.gamertag("Anna B", "."));
    }
}
