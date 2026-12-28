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
package de.datenente.cyberente.party;

import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.NetworkServer;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Who is on which server, from any thread. Players of other servers are only known if the network is on and their server
 * tells their names. Hidden players (vanish) are only in {@link #online}.
 */
final class Whereabouts {

    private final Network network;

    Whereabouts(Network network) {
        this.network = network;
    }

    /** By name, ignoring case; also Bedrock players. Empty if nobody with this name is online or the player is hidden. */
    Optional<Person> find(String name) {
        return visible().filter(person -> person.name().equalsIgnoreCase(name)).findFirst();
    }

    /** Names of everybody who can be seen, sorted. */
    Set<String> names() {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        visible().map(Person::name).forEach(names::add);
        return names;
    }

    /** Name of the server the player is on; empty if offline or hidden. */
    Optional<String> serverOf(UUID player) {
        Player here = Bukkit.getPlayer(player);
        if (here != null) {
            return this.network.isHidden(here) ? Optional.empty() : Optional.of(this.network.serverName());
        }
        return otherServers()
                .filter(server -> server.players().containsKey(player))
                .map(NetworkServer::name)
                .findFirst();
    }

    /** Everybody, also hidden players of this server. */
    Collection<UUID> online() {
        Set<UUID> online = new HashSet<>();
        Bukkit.getOnlinePlayers().forEach(player -> online.add(player.getUniqueId()));
        otherServers().forEach(server -> online.addAll(server.players().keySet()));
        return online;
    }

    private Stream<Person> visible() {
        Stream<Person> here = Bukkit.getOnlinePlayers().stream()
                .filter(player -> !this.network.isHidden(player))
                .map(Person::of);
        Stream<Person> elsewhere = otherServers()
                .map(NetworkServer::players)
                .map(Map::entrySet)
                .flatMap(Set::stream)
                .map(player -> new Person(player.getKey(), player.getValue()));
        return Stream.concat(here, elsewhere);
    }

    private Stream<NetworkServer> otherServers() {
        // An old list says nothing about who is online
        List<NetworkServer> servers = this.network.isReady() ? this.network.servers() : List.of();
        return servers.stream().filter(server -> !server.name().equals(this.network.serverName()));
    }
}
