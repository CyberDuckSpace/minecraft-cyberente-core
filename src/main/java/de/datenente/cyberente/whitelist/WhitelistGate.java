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

import com.destroystokyo.paper.event.profile.ProfileWhitelistVerifyEvent;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;
import java.util.logging.Logger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.jspecify.annotations.Nullable;

/**
 * Lets only players of the whitelist in. OPs always get in, without asking the database; without an answer nobody else does,
 * also those on the whitelist of the server. The server calls this on a thread for logins, so it may wait.
 */
final class WhitelistGate implements Listener {

    /** The client waits up to 30 seconds. */
    static final Duration MAX_WAIT = Duration.ofSeconds(8);

    private final Logger logger;
    private final Whitelist whitelist;
    private final Predicate<UUID> operators;
    private final Messages messages;
    private final Duration maxWait;

    /** @param operators whether somebody is an OP; asked from any thread */
    WhitelistGate(Logger logger, Whitelist whitelist, Predicate<UUID> operators, Messages messages, Duration maxWait) {
        this.logger = logger;
        this.whitelist = whitelist;
        this.operators = operators;
        this.messages = messages;
        this.maxWait = maxWait;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        // Closed first: whatever goes wrong below, the player stays outside
        event.setLoginResult(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST);
        event.kickMessage(this.messages.text("whitelist.kick.unknown"));
        UUID id = event.getUniqueId();
        if (this.operators.test(id)) {
            event.allow();
            return;
        }
        Access access = ask(id);
        if (access == null) return;
        if (!access.isAllowed()) {
            boolean wasListed = access.name() != null;
            event.kickMessage(this.messages.text(wasListed ? "whitelist.kick.removed" : "whitelist.kick.not-listed"));
            return;
        }
        if (access.listed() && !event.getName().equals(access.name())) {
            this.whitelist.rename(new Person(id, event.getName()));
        }
        event.allow();
    }

    /**
     * Then the server looks at its own whitelist, which may be some seconds behind. The database has just let this player in, so
     * that counts. Until somebody switches the list the server decides itself.
     */
    @EventHandler
    public void onVerify(ProfileWhitelistVerifyEvent event) {
        if (this.whitelist.last().switched()) event.setWhitelisted(true);
    }

    /** Null without an answer. The database logs its failures itself. */
    private @Nullable Access ask(UUID id) {
        try {
            return this.whitelist.access(id).get(this.maxWait.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            this.logger.warning("The database is too slow for the whitelist, only OPs get in.");
        } catch (ExecutionException ex) {
            this.logger.fine("Nobody but OPs gets in: " + ex.getMessage());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return null;
    }
}
