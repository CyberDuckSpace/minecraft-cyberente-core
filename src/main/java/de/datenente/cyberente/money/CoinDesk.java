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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** What a player does with items that hold money, and what they are told about it. */
final class CoinDesk {

    static final String PERMISSION = "cyberente.money.withdraw";

    private final CoinItems coins;
    private final MoneyService money;
    private final PlayModes modes;
    private final TaskScheduler scheduler;
    private final Messages messages;

    /** Items being paid in: a second click waits for the first one. */
    private final Set<UUID> redeeming = ConcurrentHashMap.newKeySet();

    CoinDesk(CoinItems coins, MoneyService money, PlayModes modes, TaskScheduler scheduler, Messages messages) {
        this.coins = coins;
        this.money = money;
        this.modes = modes;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** On the player's thread. @param mode whose money it is */
    void withdraw(Player player, PlayMode mode, long amount) {
        if (amount > CoinItems.MAX_AMOUNT) {
            this.messages.send(player, "money.coin.limit", this.money.text(CoinItems.MAX_AMOUNT));
            return;
        }
        // Asked again when the item is handed out
        if (!CoinItems.hasRoom(player)) {
            this.messages.send(player, "money.coin.no-room");
            return;
        }
        this.coins.in(mode).withdraw(player, amount).whenComplete((withdrawal, error) -> {
            if (error == null) this.tell(player, mode, amount, withdrawal);
            else this.messages.send(player, "common.database-unavailable");
        });
    }

    private void tell(Player player, PlayMode mode, long amount, CoinItems.Withdrawal withdrawal) {
        switch (withdrawal.outcome()) {
            case ITEM ->
                this.messages.send(
                        player,
                        "money.coin.withdrawn",
                        this.money.text(amount),
                        this.money.textShort(withdrawal.balance()));
            case ACCOUNT -> {
                if (this.modes.of(player).equals(mode)) this.messages.send(player, "money.coin.no-room");
                else this.messages.send(player, "money.coin.left-mode", this.modes.name(mode));
            }
            case NOT_ENOUGH, ALREADY_GIVEN ->
                this.messages.send(player, "money.not-enough", this.money.textBoth(withdrawal.balance()));
        }
    }

    /**
     * Pays an item in. It stays with the player until the money is booked, so nothing is lost if the database is gone;
     * what is left of it afterwards is worth nothing. On the player's thread.
     */
    void redeem(Player player, UUID number) {
        if (!this.redeeming.add(number)) return;
        Runnable done = () -> this.redeeming.remove(number);
        this.coins
                .in(this.modes.of(player))
                .redeem(player.getUniqueId(), number)
                .whenComplete((redemption, error) -> {
                    if (error != null) {
                        done.run();
                        this.messages.send(player, "common.database-unavailable");
                        return;
                    }
                    Runnable finish = () -> {
                        if (isWorthless(redemption.status())) take(player, number);
                        done.run();
                        this.tell(player, redemption);
                    };
                    if (this.scheduler.runOn(player, finish, done) == null) done.run();
                });
    }

    /** An unknown item stays: it may belong to the database of another server. */
    private static boolean isWorthless(Redemption.Status status) {
        return switch (status) {
            case PAID, ALREADY_YOURS, COPY -> true;
            case UNKNOWN, ACCOUNT_FULL, OTHER_MODE -> false;
        };
    }

    private void tell(Player player, Redemption redemption) {
        Component amount = this.money.text(redemption.amount());
        switch (redemption.status()) {
            case PAID ->
                this.messages.send(
                        player,
                        "money.coin.redeemed",
                        amount,
                        this.money.textShort(redemption.balance().amount()));
            case ALREADY_YOURS -> this.messages.send(player, "money.coin.already-yours", amount);
            case COPY -> this.messages.send(player, "money.coin.copy");
            case OTHER_MODE ->
                this.messages.send(player, "money.coin.other-mode", amount, this.modes.name(redemption.mode()));
            case UNKNOWN -> this.messages.send(player, "money.coin.unknown");
            case ACCOUNT_FULL -> this.messages.send(player, "money.account-full", player.getName());
        }
    }

    /** Takes the item, wherever it is by now, and copies of it. What is not here any more is worth nothing. */
    private static void take(Player player, UUID number) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (isNumber(inventory.getItem(slot), number)) inventory.setItem(slot, null);
        }
        if (isNumber(player.getItemOnCursor(), number)) player.setItemOnCursor(null);
    }

    private static boolean isNumber(ItemStack item, UUID number) {
        return CoinStack.number(item).filter(number::equals).isPresent();
    }

    /** After the join: money of items that got lost on their way. */
    void returnLost(Player player) {
        this.coins.returnLost(player.getUniqueId(), Instant.now()).thenAccept(amount -> {
            if (amount > 0) this.messages.send(player, "money.coin.returned", this.money.text(amount));
        });
    }
}
