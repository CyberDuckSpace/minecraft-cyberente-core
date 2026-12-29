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

import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

/**
 * Keeps the whitelist of the server itself as it is in the database, also after changes from another server or by a command
 * of Minecraft. It is what counts when the core is gone.
 */
final class ServerWhitelist implements Consumer<Snapshot> {

    /**
     * What has to be done on the server.
     *
     * @param on empty if that stays as it is
     */
    record Changes(Set<UUID> added, Set<UUID> removed, Optional<Boolean> on) {

        /**
         * @param listed who is on the whitelist of the server
         * @param isOn whether that is on
         */
        static Changes between(Snapshot wanted, Set<UUID> listed, boolean isOn) {
            Set<UUID> added = wanted.players().stream().map(Person::id).collect(Collectors.toCollection(HashSet::new));
            Set<UUID> removed = new HashSet<>(listed);
            removed.removeAll(added);
            added.removeAll(listed);
            boolean switches = wanted.switched() && wanted.enabled() != isOn;
            return new Changes(added, removed, switches ? Optional.of(wanted.enabled()) : Optional.empty());
        }

        boolean isEmpty() {
            return this.added.isEmpty() && this.removed.isEmpty() && this.on.isEmpty();
        }
    }

    private final Logger logger;
    private final TaskScheduler scheduler;
    private volatile Snapshot wanted = Snapshot.EMPTY;

    ServerWhitelist(Logger logger, TaskScheduler scheduler) {
        this.logger = logger;
        this.scheduler = scheduler;
    }

    /** From any thread, often: there is only work for the server if something is different. */
    @Override
    public void accept(Snapshot now) {
        this.wanted = now;
        if (!changes().isEmpty()) this.scheduler.runGlobal(this::apply);
    }

    /** From any thread: Paper keeps the list in a concurrent map. */
    private Changes changes() {
        Set<UUID> listed = Bukkit.getWhitelistedPlayers().stream()
                .map(OfflinePlayer::getUniqueId)
                .collect(Collectors.toSet());
        return Changes.between(this.wanted, listed, Bukkit.hasWhitelist());
    }

    /** Compares again: there may be a newer list by now. */
    private void apply() {
        Changes changes = changes();
        changes.added().forEach(id -> Bukkit.getOfflinePlayer(id).setWhitelisted(true));
        changes.removed().forEach(id -> Bukkit.getOfflinePlayer(id).setWhitelisted(false));
        changes.on().ifPresent(on -> {
            Bukkit.setWhitelist(on);
            this.logger.info("The whitelist of the server is " + (on ? "on" : "off") + " now, as in the database.");
        });
    }
}
