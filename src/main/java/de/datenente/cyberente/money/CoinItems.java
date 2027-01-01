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

import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Money as an item: one item with a worth, which pays once. For the CyberEnte plugins, with items the server pays for.
 *
 * <pre>{@code
 * // Loot: the item is made on the thread of the database, put it into the chest on the thread of the chest
 * coins.issue(250, "loot moon_base").thenAccept(item -> scheduler.runAt(place, () -> chest.addItem(item)));
 * // Reward: into the inventory, or onto the account if there is no room
 * coins.give(player, 100, "mission moon_crystal", "space:mission:moon_crystal:3:" + player.getUniqueId());
 * }</pre>
 *
 * <p>An item has a mode and can only be paid in there. What {@code CyberEnteCore#getCoins} gives makes those of the main
 * mode, {@link #in} those of another one.
 *
 * <p>The futures behave as in {@link MoneyService}: they complete on another thread and fail if the database is gone.
 * Amounts are {@code 1..}{@link #MAX_AMOUNT}, everything else is an {@code IllegalArgumentException}. Never copy an item
 * for a second player, only one of both would get money.
 */
public final class CoinItems {

    /** The most one item can hold, as much as the largest reward: a lost item should hurt, but not ruin anybody. */
    public static final int MAX_AMOUNT = 1_000_000;

    static final String REDEEM = "coin redeem";
    static final String RETURN = "coin return";

    private final CoinDatabase database;
    /** Of the mode of the items. */
    private final MoneyService money;

    private final CoinStack stack;
    private final TaskScheduler scheduler;

    /** Where the money is now. */
    public enum Outcome {
        /** In an item in the inventory of the player. */
        ITEM,
        /** On the account: the player had no room, was dead, gone or in another mode. */
        ACCOUNT,
        /** Nothing happened, the player has too little. Only if the player pays. */
        NOT_ENOUGH,
        /** Nothing happened, the key was used before. */
        ALREADY_GIVEN
    }

    /** @param balance of the player after paying for the item */
    record Withdrawal(Outcome outcome, long balance) {}

    CoinItems(CoinDatabase database, MoneyService money, CoinStack stack, TaskScheduler scheduler) {
        this.database = database;
        this.money = money;
        this.stack = stack;
        this.scheduler = scheduler;
    }

    /** The items of a mode. */
    public CoinItems in(PlayMode mode) {
        return new CoinItems(this.database, this.money.in(mode), this.stack, this.scheduler);
    }

    // region Paid by the server
    /** Makes an item for nobody in particular, such as loot. */
    public CompletableFuture<ItemStack> issue(long amount, String reason) {
        return issue(amount, reason, BookingRequest.newKey()).thenApply(Optional::orElseThrow);
    }

    /**
     * Makes an item at most once.
     *
     * @param reason for the log, e.g. {@code loot moon_base}
     * @param key see {@link MoneyService#deposit(UUID, long, String, String)}
     * @return empty if the key was used before
     */
    public CompletableFuture<Optional<ItemStack>> issue(long amount, String reason, String key) {
        CoinIssue issue = CoinIssue.gift(this.money.mode(), null, amount, reason, key);
        return this.database
                .issue(issue)
                .thenApply(booking -> booking.status() == Booking.Status.BOOKED
                        ? Optional.of(this.stack.create(issue.number(), amount))
                        : Optional.empty());
    }

    /** Gives a player an item. From any thread. */
    public CompletableFuture<Outcome> give(Player player, long amount, String reason) {
        return give(player, amount, reason, BookingRequest.newKey());
    }

    /** Gives a player an item at most once, see {@link #issue(long, String, String)}. */
    public CompletableFuture<Outcome> give(Player player, long amount, String reason, String key) {
        CoinIssue issue = CoinIssue.gift(this.money.mode(), player.getUniqueId(), amount, reason, key);
        return this.database
                .issue(issue)
                .thenCompose(booking -> booking.status() == Booking.Status.BOOKED
                        ? handOut(player, issue)
                        : CompletableFuture.completedFuture(Outcome.ALREADY_GIVEN));
    }
    // endregion

    // region Paid by the player
    /** Turns money of the player into an item. */
    CompletableFuture<Withdrawal> withdraw(Player player, long amount) {
        CoinIssue issue = CoinIssue.withdraw(this.money.mode(), player.getUniqueId(), amount);
        return this.database.issue(issue).thenCompose(booking -> {
            this.money.remember(player.getUniqueId(), booking.payer());
            CompletableFuture<Outcome> outcome = booking.status() == Booking.Status.BOOKED
                    ? handOut(player, issue)
                    : CompletableFuture.completedFuture(Outcome.NOT_ENOUGH);
            return outcome.thenApply(done -> new Withdrawal(done, booking.balance()));
        });
    }

    /** Only an item of this mode is paid. */
    CompletableFuture<Redemption> redeem(UUID player, UUID number) {
        return this.redeem(player, number, REDEEM, this.money.mode());
    }

    private CompletableFuture<Redemption> redeem(UUID player, UUID number, String reason, @Nullable PlayMode where) {
        return this.database.redeem(player, number, reason, where).thenApply(redemption -> {
            this.money.in(redemption.mode()).remember(player, redemption.balance());
            return redemption;
        });
    }
    // endregion

    // region Handing out
    /** Whether an item fits into the inventory. On the player's thread. */
    static boolean hasRoom(Player player) {
        return player.getInventory().firstEmpty() >= 0;
    }

    /** The money is in the item already: it goes to the player, or its money onto the account. */
    private CompletableFuture<Outcome> handOut(Player player, CoinIssue issue) {
        CompletableFuture<Outcome> outcome = new CompletableFuture<>();
        Runnable giveBack =
                () -> this.giveBack(player.getUniqueId(), issue.number()).whenComplete((amount, error) -> {
                    if (error == null) outcome.complete(Outcome.ACCOUNT);
                    else outcome.completeExceptionally(error);
                });
        Runnable give = () -> {
            if (!put(player, issue)) {
                giveBack.run();
                return;
            }
            // Should this fail, the money goes back on the next join and the item is worth nothing
            this.database.delivered(issue.number());
            outcome.complete(Outcome.ITEM);
        };
        if (this.scheduler.runOn(player, give, giveBack) == null) giveBack.run();
        return outcome;
    }

    private boolean put(Player player, CoinIssue issue) {
        // In another mode he could not pay it in
        if (!this.money.of(player).mode().equals(issue.mode())) return false;
        // What a dead player gets is lost on the respawn
        if (!player.isConnected() || player.isDead() || !hasRoom(player)) return false;
        player.getInventory().addItem(this.stack.create(issue.number(), issue.amount()));
        // On the disk before the money counts as delivered: a crash loses neither
        player.saveData();
        return true;
    }

    /** @return what the player got back, 0 if somebody was faster */
    private CompletableFuture<Long> giveBack(UUID player, UUID number) {
        return this.redeem(player, number, RETURN, null).thenApply(redemption -> switch (redemption.status()) {
            case PAID -> redemption.amount();
            case ALREADY_YOURS, COPY, UNKNOWN, OTHER_MODE -> 0L;
            // Still there for the next join
            case ACCOUNT_FULL -> throw new IllegalStateException("The account of " + player + " is full");
        });
    }

    /**
     * Gives back the money of items that never reached the player, to the mode each is from.
     *
     * @param before when the player came; younger items may be on their way
     * @return the sum
     */
    CompletableFuture<Long> returnLost(UUID player, Instant before) {
        return this.database.undelivered(player, before).thenCompose(numbers -> {
            Stream<CompletableFuture<Long>> all = numbers.stream().map(number -> this.giveBack(player, number));
            return sum(all.toList());
        });
    }

    private static CompletableFuture<Long> sum(List<CompletableFuture<Long>> amounts) {
        return amounts.stream()
                .reduce(CompletableFuture.completedFuture(0L), (one, other) -> one.thenCombine(other, Long::sum));
    }
    // endregion
}
