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

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.jspecify.annotations.Nullable;

/**
 * The money some players have in the mode they are in, as last read from the database, for plugins that show it all the time, such as in a sidebar.
 * Reading happens only when asked to and in the background, never for {@link #text}.
 */
public final class Balances {

    private final Supplier<Optional<MoneyService>> money;
    private final Map<UUID, Long> known = new ConcurrentHashMap<>();
    /** One question per player at a time: a slow database must not pile them up. */
    private final Set<UUID> asking = ConcurrentHashMap.newKeySet();

    /** @param money empty while the money is switched off */
    public Balances(Supplier<Optional<MoneyService>> money) {
        this.money = money;
    }

    /** {@code 1,2k Space Coins}, or null if there is no money or it is not known yet. */
    public @Nullable String text(UUID player) {
        Long amount = this.known.get(player);
        if (amount == null) return null;
        return this.money.get().map(service -> service.formatShort(amount)).orElse(null);
    }

    /** {@link #text} for the player to see, with the symbol of the currency. */
    public @Nullable Component shown(UUID player) {
        Long amount = this.known.get(player);
        if (amount == null) return null;
        return this.money.get().map(service -> service.textShort(amount)).orElse(null);
    }

    /** Reads these players again and forgets all others. A player who cannot be read keeps what was known. */
    public void refresh(Collection<UUID> players) {
        this.known.keySet().retainAll(players);
        players.forEach(this::read);
    }

    /** Reads one player again. */
    public void read(UUID player) {
        MoneyService service =
                this.money.get().filter(MoneyService::isAvailable).orElse(null);
        if (service == null || !this.asking.add(player)) return;
        // The money service logs what went wrong
        service.of(player).balance(player).whenComplete((amount, error) -> {
            this.asking.remove(player);
            if (error == null) this.known.put(player, amount);
        });
    }
}
