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

import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class SwitchProblemTest {

    private static final ServerAddress JAVA = new ServerAddress("play.example.org", 25565);
    private static final ServerAddress NONE = new ServerAddress("", 25565);
    private static final ServerAddress BEDROCK = new ServerAddress("play.example.org", 19132);

    private static NetworkServer server(
            ServerAddress java, ServerAddress bedrock, boolean transfers, boolean online, int players) {
        return new NetworkServer("zwei", "", Map.of(), java, bedrock, transfers, online, players, 20, Map.of());
    }

    private static Optional<SwitchProblem> check(@Nullable NetworkServer target) {
        return SwitchProblem.of(target, "eins", false, 0);
    }

    @Test
    void aRunningServerWithAnAddressIsFine() {
        NetworkServer target = server(JAVA, BEDROCK, true, true, 19);
        assertEquals(Optional.empty(), check(target));
        assertEquals(Optional.empty(), SwitchProblem.of(target, "eins", true, 0));
    }

    @Test
    void everythingElseIsRefused() {
        assertEquals(Optional.of(SwitchProblem.UNKNOWN), check(null));
        assertEquals(
                Optional.of(SwitchProblem.CURRENT),
                SwitchProblem.of(server(JAVA, BEDROCK, true, true, 0), "zwei", false, 0));
        assertEquals(Optional.of(SwitchProblem.OFFLINE), check(server(JAVA, BEDROCK, true, false, 0)));
        assertEquals(Optional.of(SwitchProblem.NO_ADDRESS), check(server(NONE, BEDROCK, true, true, 0)));
        assertEquals(Optional.of(SwitchProblem.NO_TRANSFERS), check(server(JAVA, BEDROCK, false, true, 0)));
        assertEquals(Optional.of(SwitchProblem.FULL), check(server(JAVA, BEDROCK, true, true, 20)));
    }

    @Test
    void bedrockNeedsItsOwnPort() {
        NetworkServer javaOnly = server(JAVA, new ServerAddress("play.example.org", 0), true, true, 0);
        assertEquals(Optional.empty(), check(javaOnly));
        assertEquals(Optional.of(SwitchProblem.NO_BEDROCK), SwitchProblem.of(javaOnly, "eins", true, 0));
    }

    @Test
    void whoComesAlongNeedsAPlaceToo() {
        NetworkServer target = server(JAVA, BEDROCK, true, true, 17);
        assertEquals(Optional.empty(), SwitchProblem.of(target, "eins", false, 2));
        assertEquals(Optional.of(SwitchProblem.FULL), SwitchProblem.of(target, "eins", false, 3));
    }
}
