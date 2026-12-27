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

import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Name to account, also for players who are on another server or were last here before there was money. */
final class AccountLookup {

    private final MoneyService money;
    /** Everybody who was ever on this server. */
    private final PlayerDatabase players;

    AccountLookup(MoneyService money, PlayerDatabase players) {
        this.money = money;
        this.players = players;
    }

    /** Empty if nobody with this name was ever here. */
    CompletableFuture<Optional<Account>> find(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return this.account(online.getUniqueId(), online.getName());
        return this.money.find(name).thenCompose(found -> {
            if (found.isPresent()) return CompletableFuture.completedFuture(found);
            return this.players
                    .getPlayer(name)
                    .thenCompose(old -> old.map(
                                    player -> this.account(UUID.fromString(player.getUuid()), player.getName()))
                            .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty())));
        });
    }

    private CompletableFuture<Optional<Account>> account(UUID player, String name) {
        return this.money.balance(player).thenApply(balance -> Optional.of(new Account(player, name, balance)));
    }
}
