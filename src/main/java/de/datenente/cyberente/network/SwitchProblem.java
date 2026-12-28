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

import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Why a player cannot switch to a server. */
enum SwitchProblem {
    DISABLED("network.switch.disabled"),
    /** The list is too old to say anything about the target. */
    UNAVAILABLE("network.unavailable"),
    UNKNOWN("network.switch.unknown"),
    CURRENT("network.switch.current"),
    OFFLINE("network.switch.offline"),
    FULL("network.switch.full"),
    NO_TRANSFERS("network.switch.no-transfers"),
    NO_ADDRESS("network.switch.no-address"),
    NO_BEDROCK("network.switch.no-bedrock");

    private final String messageKey;

    SwitchProblem(String messageKey) {
        this.messageKey = messageKey;
    }

    /** {@code {0}} is the name of the server. */
    String messageKey() {
        return this.messageKey;
    }

    /**
     * @param target null if there is no such server
     * @param own name of this server
     * @param ahead players who go there at the same time and get their places first
     */
    static Optional<SwitchProblem> of(@Nullable NetworkServer target, String own, boolean bedrock, int ahead) {
        if (target == null) return Optional.of(UNKNOWN);
        if (target.name().equals(own)) return Optional.of(CURRENT);
        if (!target.online()) return Optional.of(OFFLINE);
        if (!target.java().isSet()) return Optional.of(NO_ADDRESS);
        if (!target.acceptsTransfers()) return Optional.of(NO_TRANSFERS);
        if (bedrock && !target.bedrock().isSet()) return Optional.of(NO_BEDROCK);
        if (target.onlinePlayers() + ahead >= target.maxPlayers()) return Optional.of(FULL);
        return Optional.empty();
    }
}
