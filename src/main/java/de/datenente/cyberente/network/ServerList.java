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

import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.command.CommandSender;

/** {@code /server list} for the console: all servers with status and players. Players get a {@link ServerMenu}. */
final class ServerList {

    /** More names only fill the chat. */
    private static final int MAX_NAMES = 20;

    private final Network network;
    private final PlayerNames names;
    private final Messages messages;

    ServerList(Network network, PlayerNames names, Messages messages) {
        this.network = network;
        this.names = names;
        this.messages = messages;
    }

    void show(CommandSender receiver) {
        if (!this.network.isReady()) {
            this.messages.send(receiver, "network.unavailable");
            return;
        }
        receiver.sendMessage(new ChatList(this.messages).title(this.messages.text("network.list.header")));
        this.network.servers().forEach(server -> receiver.sendMessage(row(server)));
    }

    private Component row(NetworkServer server) {
        if (!server.online()) return this.messages.text("network.list.offline", ServerNames.shown(server.name()));
        boolean here = server.name().equals(this.network.serverName());
        return this.messages.text(
                here ? "network.list.here" : "network.list.online",
                ServerNames.shown(server.name()),
                server.onlinePlayers(),
                server.maxPlayers(),
                names(server));
    }

    private Component names(NetworkServer server) {
        if (server.players().isEmpty()) return Component.empty();
        Component shown = names(this.names, server, MAX_NAMES);
        int more = server.players().size() - MAX_NAMES;
        if (more > 0) return this.messages.text("network.list.names-more", shown, more);
        return this.messages.text("network.list.names", shown);
    }

    /** The first players of a server in alphabetical order. */
    static Component names(PlayerNames names, NetworkServer server, int limit) {
        List<Component> first = server.players().entrySet().stream()
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .limit(limit)
                .map(player -> names.of(player.getKey(), player.getValue()))
                .toList();
        return Component.join(JoinConfiguration.commas(true), first);
    }
}
