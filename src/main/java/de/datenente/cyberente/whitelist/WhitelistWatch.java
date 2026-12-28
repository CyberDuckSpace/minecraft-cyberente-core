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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerKickEvent;

/**
 * Reads the list often, so that what another server or a website changes also arrives here: whoever was taken off it has to
 * leave. Without an answer of the database everybody who is here may stay.
 */
final class WhitelistWatch {

    static final Duration PERIOD = Duration.ofSeconds(5);

    private final Logger logger;
    private final Whitelist whitelist;
    private final Executor executor;
    private final TaskScheduler scheduler;
    private final Messages messages;
    private final AtomicBoolean waiting = new AtomicBoolean();
    private volatile Snapshot last = Snapshot.EMPTY;
    private volatile boolean failed;

    /** @param executor database threads */
    WhitelistWatch(Logger logger, Whitelist whitelist, Executor executor, TaskScheduler scheduler, Messages messages) {
        this.logger = logger;
        this.whitelist = whitelist;
        this.executor = executor;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** Not before the first tick: only then the server surely has the whitelist of Minecraft, which is taken only once. */
    void start() {
        this.scheduler.runGlobalLater(() -> this.scheduler.runAsyncTimer(handle -> check(), Duration.ZERO, PERIOD), 1);
    }

    /** Names on the list, from memory. */
    List<String> names() {
        return this.last.players().stream().map(Person::name).toList();
    }

    /** Reads the list now. Never more than one waits: a slow database must not pile them up. */
    void check() {
        if (!this.waiting.compareAndSet(false, true)) return;
        try {
            this.executor.execute(() -> {
                this.waiting.set(false);
                read();
            });
        } catch (RejectedExecutionException ex) {
            this.waiting.set(false);
            this.logger.fine("The database is closed already.");
        }
    }

    private void read() {
        Snapshot now;
        try {
            now = this.whitelist.read();
        } catch (RuntimeException ex) {
            if (!this.failed) {
                this.logger.log(Level.WARNING, "No whitelist, only OPs can join until it is back: " + ex.getMessage());
            }
            this.failed = true;
            return;
        }
        if (this.failed) this.logger.info("The whitelist is back.");
        this.failed = false;
        this.last = now;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (now.mustLeave(player.getUniqueId())) this.scheduler.runOn(player, () -> sendAway(player), null);
        }
    }

    private void sendAway(Player player) {
        if (player.isOp()) return;
        player.kick(this.messages.text("whitelist.kick.removed"), PlayerKickEvent.Cause.WHITELIST);
    }
}
