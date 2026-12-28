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
package de.datenente.cyberente.friends;

import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.network.Whereabouts;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Name to player, also for those who are offline, on another server or were last here before there were friends. */
final class FriendLookup {

    private final FriendBook book;
    private final Whereabouts whereabouts;
    /** Everybody who was ever on this server. */
    private final PlayerDatabase players;

    FriendLookup(FriendBook book, Whereabouts whereabouts, PlayerDatabase players) {
        this.book = book;
        this.whereabouts = whereabouts;
        this.players = players;
    }

    /** Empty if nobody with this name was ever here. */
    CompletableFuture<Optional<Person>> find(String name) {
        Player here = Bukkit.getPlayerExact(name);
        Optional<Person> known = Optional.ofNullable(here)
                .map(Person::of)
                .or(() -> this.whereabouts.find(name))
                .or(() -> this.book.find(name));
        if (known.isPresent()) return CompletableFuture.completedFuture(known);
        return this.players
                .getPlayer(name)
                .thenApply(old -> old.map(player -> new Person(UUID.fromString(player.getUuid()), player.getName())));
    }
}
