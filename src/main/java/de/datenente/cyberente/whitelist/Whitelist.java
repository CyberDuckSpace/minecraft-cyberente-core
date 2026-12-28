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

import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.network.Person;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Logger;
import org.hibernate.Session;

/**
 * The whitelist in the shared database. It counts the UUIDs, names are only for people. The first time a server sees that the
 * list is on it adds its whitelist of Minecraft. Everything runs on database threads.
 */
final class Whitelist {

    private final Logger logger;
    private final PluginDatabase database;
    private final WhitelistTables tables;

    /** Asked from a database thread. */
    private final Supplier<Collection<Person>> minecraftPlayers;

    /** @param minecraftPlayers who is on the whitelist of Minecraft of this server */
    Whitelist(
            Logger logger,
            PluginDatabase database,
            WhitelistTables tables,
            Supplier<Collection<Person>> minecraftPlayers) {
        this.logger = logger;
        this.database = database;
        this.tables = tables;
        this.minecraftPlayers = minecraftPlayers;
    }

    /** What the list says about somebody who wants to join. Fails if the database does not answer. */
    CompletableFuture<Access> access(UUID player) {
        return this.database.supplyAsync("read the whitelist", session -> {
            Access access = this.tables.access(session, player);
            if (!access.needsImport()) return access;
            importOnce(session);
            return this.tables.access(session, player);
        });
    }

    /**
     * The whole list, on the current thread.
     *
     * @throws RuntimeException if the database does not answer
     */
    Snapshot read() {
        return this.database.getHibernateConnection().fromTransaction(session -> {
            if (this.tables.needsImport(session)) importOnce(session);
            return this.tables.snapshot(session);
        });
    }

    /** The whole list. */
    CompletableFuture<Snapshot> snapshot() {
        return this.database.supplyAsync("read the whitelist", this.tables::snapshot);
    }

    /** @param page from 1; one that does not exist becomes the nearest */
    CompletableFuture<WhitelistPage> page(int page) {
        return this.database.supplyAsync("read the whitelist", session -> this.tables.page(session, page));
    }

    /** False if the player is on it already. */
    CompletableFuture<Boolean> add(Person player, Editor by) {
        return this.database.supplyAsync(
                "add to the whitelist", session -> this.tables.add(session, player, EntrySource.COMMAND, by));
    }

    /**
     * Takes everybody with this name off the list.
     *
     * @return who that was; empty if nobody on it has the name
     */
    CompletableFuture<List<Person>> remove(String name, Editor by) {
        return this.database.supplyAsync("remove from the whitelist", session -> {
            List<Person> found = this.tables.find(session, name);
            found.forEach(player -> this.tables.remove(session, player.id(), by));
            return found;
        });
    }

    /** The player has a new name. */
    void rename(Person player) {
        this.database.supplyAsync("rename on the whitelist", session -> {
            this.tables.rename(session, player);
            return null;
        });
    }

    /** @return how many players came from the whitelist of Minecraft */
    CompletableFuture<Integer> setEnabled(boolean enabled, Editor by) {
        return this.database.supplyAsync("switch the whitelist", session -> {
            // First, so nobody of this server is missing for a moment
            int added = enabled ? importOnce(session) : 0;
            this.tables.setEnabled(session, enabled, by);
            return added;
        });
    }

    private int importOnce(Session session) {
        int added = this.tables.importOnce(session, this.minecraftPlayers.get());
        if (added > 0) this.logger.info("Added " + added + " players from the whitelist of Minecraft.");
        return added;
    }
}
