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
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import org.geysermc.floodgate.api.FloodgateApi;

/**
 * Asks Floodgate for a Bedrock player. Only load this class if Floodgate runs on this server. Whoever has linked his account
 * with one of Java joins with that one, so he is on the list by its name.
 */
final class FloodgateSearch implements PlayerSearch {

    private static final Duration MAX_WAIT = Duration.ofSeconds(10);

    private final Logger logger;

    FloodgateSearch(Logger logger) {
        this.logger = logger;
    }

    @Override
    public CompletableFuture<Optional<Person>> find(String name) {
        FloodgateApi floodgate = FloodgateApi.getInstance();
        String prefix = floodgate.getPlayerPrefix();
        String gamertag = gamertag(name, prefix);
        return floodgate
                .getUuidFor(gamertag)
                .orTimeout(MAX_WAIT.toSeconds(), TimeUnit.SECONDS)
                .thenApply(id ->
                        Optional.ofNullable(id).map(found -> new Person(found, prefix + gamertag.replace(' ', '_'))))
                .exceptionally(failure -> {
                    this.logger.warning("Floodgate could not find a player: " + failure.getMessage());
                    return Optional.empty();
                });
    }

    /** The name at Xbox: on the server it has a prefix and no spaces. */
    static String gamertag(String name, String prefix) {
        String own = name.startsWith(prefix) ? name.substring(prefix.length()) : name;
        return own.replace('_', ' ');
    }
}
