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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Finds where the servers do not fit together (ADR-074): a group with other kinds of data elsewhere, or a second server
 * with the same id, which happens when a server is copied with its config.
 */
final class SyncCheck {

    private SyncCheck() {}

    /** @return problems for the log; empty if all fits */
    static List<String> problems(NetworkSettings own, List<NetworkServer> servers) {
        List<String> problems = new ArrayList<>();
        for (NetworkServer other : servers) {
            if (other.name().equals(own.server())) continue;
            if (!other.id().isEmpty() && other.id().equals(own.serverId())) {
                problems.add(
                        other.name() + " has the same id as this server (network.server.id); delete it on the copy");
            }
            for (Map.Entry<String, List<String>> group : own.sync().entrySet()) {
                List<String> there = other.sync().get(group.getKey());
                if (there != null && !sameKinds(group.getValue(), there)) {
                    problems.add("group " + group.getKey() + " has " + group.getValue() + " here but " + there + " on "
                            + other.name() + ", so they differ in what is shared");
                }
            }
        }
        return problems;
    }

    private static boolean sameKinds(List<String> here, List<String> there) {
        return new HashSet<>(Objects.requireNonNullElse(here, List.of()))
                .equals(new HashSet<>(Objects.requireNonNullElse(there, List.of())));
    }
}
