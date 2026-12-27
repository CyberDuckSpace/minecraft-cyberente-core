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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.npc.NpcLook;
import de.datenente.cyberente.npc.NpcRole;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.entity.Player;

/** The NPC that brings players to another server: shows who is there and invites everybody who comes close. */
final class ServerGuide implements NpcRole {

    /** Clothes, chosen by the name of the server, so every server keeps its color. */
    private static final List<Color> COLORS = List.of(
            Color.fromRGB(0x43A047),
            Color.fromRGB(0xE53935),
            Color.fromRGB(0x5E35B1),
            Color.fromRGB(0xFFC107),
            Color.fromRGB(0x1E88E5),
            Color.fromRGB(0x00ACC1));

    private final Network network;
    private final Messages messages;

    ServerGuide(Network network, Messages messages) {
        this.network = network;
        this.messages = messages;
    }

    @Override
    public NpcLook look(String server) {
        return new NpcLook(this.messages.text("network.npc.title", displayName(server)), status(server), color(server));
    }

    private Component status(String server) {
        if (!this.network.canSwitch() || !this.network.isReady()) return this.messages.text("network.npc.description");
        return online(server)
                .map(target -> this.messages.text("network.npc.online", target.onlinePlayers()))
                .orElseGet(() -> this.messages.text("network.npc.offline"));
    }

    @Override
    public Optional<Component> greeting(Player player, String server) {
        if (!this.network.canSwitch() || !this.network.isReady()) return Optional.empty();
        String name = displayName(server);
        if (online(server).isEmpty()) {
            return Optional.of(this.messages.text("network.npc.greeting-offline", name, player.getName()));
        }
        List<Component> greetings = List.of(
                this.messages.text("network.npc.greeting-1", name, player.getName()),
                this.messages.text("network.npc.greeting-2", name, player.getName()),
                this.messages.text("network.npc.greeting-3", name, player.getName()));
        return Optional.of(greetings.get(ThreadLocalRandom.current().nextInt(greetings.size())));
    }

    @Override
    public boolean sees(Player player) {
        return !this.network.isHidden(player);
    }

    private Optional<NetworkServer> online(String server) {
        return this.network.servers().stream()
                .filter(other -> other.online() && other.name().equals(server))
                .findFirst();
    }

    static Color color(String server) {
        return COLORS.get(Math.floorMod(server.hashCode(), COLORS.size()));
    }

    /** Names in the config are lower case. */
    static String displayName(String server) {
        return server.isEmpty() ? server : server.substring(0, 1).toUpperCase(Locale.ROOT) + server.substring(1);
    }
}
