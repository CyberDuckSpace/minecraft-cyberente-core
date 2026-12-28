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
package de.datenente.cyberente.whitelist;

import com.destroystokyo.paper.profile.PlayerProfile;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Who is here, then Mojang for names of Java and Floodgate for all others. Old names on this server only help with Bedrock and
 * only if Floodgate does not know better: on Java somebody else can have the name by now.
 */
final class AccountSearch implements PlayerSearch {

    private static final Pattern JAVA_NAME = Pattern.compile("\\w{1,16}");

    private final Logger logger;
    private final TaskScheduler scheduler;
    private final PlayerSearch bedrock;
    private final PlayerDatabase players;

    /** @param bedrock asks Floodgate */
    AccountSearch(Logger logger, TaskScheduler scheduler, PlayerSearch bedrock, PlayerDatabase players) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.bedrock = bedrock;
        this.players = players;
    }

    /** Whether a Java player can have this name; those of Bedrock start with a dot. */
    static boolean isJavaName(String name) {
        return JAVA_NAME.matcher(name).matches();
    }

    @Override
    public CompletableFuture<Optional<Person>> find(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return CompletableFuture.completedFuture(Optional.of(Person.of(online)));
        if (isJavaName(name)) return askMojang(name);
        return this.bedrock.find(name).thenCompose(found -> {
            if (found.isPresent()) return CompletableFuture.completedFuture(found);
            return this.players
                    .getPlayer(name)
                    .thenApply(
                            old -> old.map(player -> new Person(UUID.fromString(player.getUuid()), player.getName())));
        });
    }

    private CompletableFuture<Optional<Person>> askMojang(String name) {
        CompletableFuture<Optional<Person>> result = new CompletableFuture<>();
        // Waits for the network
        this.scheduler.runAsync(() -> {
            try {
                result.complete(complete(Bukkit.createProfile(name)));
            } catch (RuntimeException ex) {
                this.logger.log(Level.WARNING, "Could not ask Mojang for a player: " + ex.getMessage(), ex);
                result.complete(Optional.empty());
            }
        });
        return result;
    }

    private static Optional<Person> complete(PlayerProfile profile) {
        if (!profile.complete(false) || profile.getId() == null || profile.getName() == null) return Optional.empty();
        return Optional.of(new Person(profile.getId(), profile.getName()));
    }
}
