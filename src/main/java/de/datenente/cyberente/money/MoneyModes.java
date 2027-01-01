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
package de.datenente.cyberente.money;

import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModes;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** One {@link MoneyService} per mode, on the same database and with the same bank. Made when it is first asked for. */
final class MoneyModes {

    private final PluginDatabase database;
    private final String server;
    private final MoneyScopes scopes;
    private final MoneySettings settings;
    private final PlayModes players;
    private final Map<PlayMode, MoneyService> services = new ConcurrentHashMap<>();

    /**
     * @param server name of this server, for the log
     * @param scopes keys of this server
     */
    MoneyModes(PluginDatabase database, String server, MoneyScopes scopes, MoneySettings settings, PlayModes players) {
        this.database = database;
        this.server = server;
        this.scopes = scopes;
        this.settings = settings;
        this.players = players;
    }

    MoneyService in(PlayMode mode) {
        return this.services.computeIfAbsent(mode, this::create);
    }

    private MoneyService create(PlayMode mode) {
        return new MoneyService(
                new MoneyDatabase(this.database, this.server, this.scopes, this.settings.bank(), mode),
                this.settings,
                mode,
                this);
    }

    /** Reads what the players on this server have in the mode they are in; each mode forgets who is not in it any more. */
    void refresh(Collection<UUID> online) {
        Map<PlayMode, List<UUID>> byMode = online.stream().collect(Collectors.groupingBy(this.players::of));
        byMode.keySet().forEach(this::in);
        this.services.forEach((mode, service) -> service.refresh(byMode.getOrDefault(mode, List.of())));
    }

    /** Who is in which mode. */
    PlayModes players() {
        return this.players;
    }
}
