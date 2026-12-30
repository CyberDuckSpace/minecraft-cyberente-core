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
package de.datenente.cyberente.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SyncCheckTest {

    private static final ServerAddress NONE = new ServerAddress("", 0);
    private static final String OWN_ID = "3546a6c2-a5c5-4f2e-b3d6-9011abf80068";

    private static NetworkSettings own(Map<String, List<String>> sync) {
        return new NetworkSettings(true, "cyberente", OWN_ID, sync, NONE, NONE, true, true, true, true, true);
    }

    private static NetworkServer other(String name, String id, Map<String, List<String>> sync) {
        return new NetworkServer(name, id, sync, NONE, NONE, true, true, 0, 20, Map.of());
    }

    @Test
    void groupsWithTheSameKindsFit() {
        NetworkSettings own = own(Map.of("bank", List.of("bank"), "vanilla", List.of("inventories", "homes")));
        List<NetworkServer> servers = List.of(
                other("cyberente", OWN_ID, own.sync()),
                other(
                        "lobby",
                        "9a8b7c6d-5e4f-4a3b-2c1d-0e9f8a7b6c5d",
                        Map.of("vanilla", List.of("homes", "inventories"))),
                other("space", "b71d04aa-2c3e-4f5a-8b6c-7d8e9f0a1b2c", Map.of("bank", List.of("bank"))));
        assertTrue(SyncCheck.problems(own, servers).isEmpty(), "a group the other has not is fine");
    }

    @Test
    void aGroupWithOtherKindsIsNamed() {
        NetworkSettings own = own(Map.of("vanilla", List.of("inventories", "homes")));
        List<String> problems = SyncCheck.problems(
                own,
                List.of(other("lobby", "9a8b7c6d-5e4f-4a3b-2c1d-0e9f8a7b6c5d", Map.of("vanilla", List.of("homes")))));
        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("lobby"), problems.getFirst());
    }

    @Test
    void aCopiedServerHasTheSameId() {
        List<String> problems = SyncCheck.problems(own(Map.of()), List.of(other("copy", OWN_ID, Map.of())));
        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("same id"), problems.getFirst());
    }
}
