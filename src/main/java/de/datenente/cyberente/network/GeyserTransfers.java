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
import java.util.function.Supplier;
import org.bukkit.plugin.Plugin;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.event.EventRegistrar;
import org.geysermc.geyser.api.event.java.ServerTransferEvent;

/**
 * Gives Bedrock clients their own address on a server switch, Geyser only knows the one for Java. Only load this class
 * if Geyser runs on this server.
 */
final class GeyserTransfers {

    private GeyserTransfers() {}

    static void listen(Plugin plugin, Supplier<List<NetworkServer>> servers) {
        GeyserApi.api()
                .eventBus()
                .subscribe(
                        EventRegistrar.of(plugin), ServerTransferEvent.class, event -> redirect(event, servers.get()));
    }

    private static void redirect(ServerTransferEvent event, List<NetworkServer> servers) {
        ServerAddress address = new ServerAddress(event.host(), event.port());
        for (NetworkServer server : servers) {
            if (!server.java().equals(address) || !server.bedrock().isSet()) continue;
            event.bedrockHost(server.bedrock().host());
            event.bedrockPort(server.bedrock().port());
            return;
        }
    }
}
