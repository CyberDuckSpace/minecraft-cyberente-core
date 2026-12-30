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
package de.datenente.cyberente.serverdata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DataScopesTest {

    private static final String ID = "3546a6c2-a5c5-4f2e-b3d6-9011abf80068";

    @Test
    void dataInNoGroupBelongsToThisServer() {
        DataScopes scopes = DataScopes.of(ID, Map.of());
        for (DataKind kind : DataKind.values()) {
            assertEquals(ID, scopes.key(kind));
            assertFalse(scopes.isShared(kind));
        }
    }

    @Test
    void aGroupIsTheKeyOfItsKinds() {
        DataScopes scopes =
                DataScopes.of(ID, Map.of("bank", List.of("bank"), "vanilla", List.of("inventories", "homes")));
        assertEquals("group:bank", scopes.key(DataKind.BANK));
        assertEquals("group:vanilla", scopes.key(DataKind.INVENTORIES));
        assertEquals("group:vanilla", scopes.key(DataKind.HOMES));
        assertEquals(ID, scopes.key(DataKind.FRIENDS));
        assertTrue(scopes.problems().isEmpty());
    }

    @Test
    void mistakesAreLeftOutAndNamed() {
        Map<String, List<String>> sync = new LinkedHashMap<>();
        sync.put("first", List.of("homes", "pets"));
        sync.put("second", List.of("homes"));
        sync.put("no name", List.of("bank"));
        DataScopes scopes = DataScopes.of(ID, sync);
        assertEquals("group:first", scopes.key(DataKind.HOMES), "the first group wins");
        assertEquals(ID, scopes.key(DataKind.BANK));
        assertEquals(3, scopes.problems().size(), scopes.problems().toString());
    }

    @Test
    void kindsHaveTheirNamesFromTheConfig() {
        for (DataKind kind : DataKind.values()) {
            assertEquals(kind, DataKind.byId(kind.id()).orElseThrow());
        }
        assertTrue(DataKind.byId("Homes").isEmpty());
    }
}
