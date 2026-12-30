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

import java.util.List;
import java.util.Map;

/**
 * {@code network} of {@code config.json}.
 *
 * @param server name of this server
 * @param serverId id of this server, the key of its own data
 * @param sync group → kinds of data, as this server shares them
 * @param java address for Java players
 * @param bedrock address for Bedrock players
 * @param playerList names of the players in the list, not only their number
 * @param switching {@code /server tp <name>}, menu and NPCs
 * @param switchEffect light and sound before a player leaves
 */
public record NetworkSettings(
        boolean enabled,
        String server,
        String serverId,
        Map<String, List<String>> sync,
        ServerAddress java,
        ServerAddress bedrock,
        boolean chat,
        boolean playerList,
        boolean joinMessages,
        boolean switching,
        boolean switchEffect) {

    /** Whether lines of this kind are sent and shown. */
    boolean uses(MessageKind kind) {
        return kind == MessageKind.CHAT ? this.chat : this.joinMessages;
    }

    boolean usesMessages() {
        return this.chat || this.joinMessages;
    }
}
