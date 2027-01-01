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
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.jspecify.annotations.Nullable;

/**
 * The money of the players, for the CyberEnte plugins. Other plugins use Vault. All servers share it, unless there is a
 * bank ({@link MoneySettings#bank()}): then it is what the player has on this server, and only the bank is shared.
 *
 * <p>In each mode ({@link PlayMode}) a player has other money with him, the bank is the same for all modes. What {@code CyberEnteCore#getMoney} gives always means
 * the main mode, wherever the player is. {@link #in} and {@link #of} give the same for another mode: ask once at the
 * start and use that to the end, then everything is booked in one mode, even if the player leaves it meanwhile.
 *
 * <p>Everything runs in the database: the futures complete on its thread, so go back to the thread of the player before
 * you touch the world. They fail with a {@code DatabaseUnavailableException} if the database is gone; then nothing was
 * booked, except for the rare case that the connection broke during the commit. Whoever has to be sure gives a key and
 * books again later: the same key never moves money twice, on no server.
 *
 * <p>Amounts are {@code 1..}{@link Amounts#MAX}, everything else is an {@code IllegalArgumentException}.
 */
public final class MoneyService {

    private final MoneyDatabase database;
    private final MoneySettings settings;
    private final PlayMode mode;
    private final MoneyModes modes;

    /** Balances of the players on this server, for Vault. Only to show, never to decide on. */
    private final Map<UUID, Balance> online = new ConcurrentHashMap<>();

    MoneyService(MoneyDatabase database, MoneySettings settings, PlayMode mode, MoneyModes modes) {
        this.database = database;
        this.settings = settings;
        this.mode = mode;
        this.modes = modes;
    }

    // region Modes
    /** The mode whose money this is; the bank belongs to all. */
    public PlayMode mode() {
        return this.mode;
    }

    /** The money of a mode. */
    public MoneyService in(PlayMode mode) {
        return this.modes.in(mode);
    }

    /** The money of the mode a player is in now; the main mode for the console. From any thread. */
    public MoneyService of(CommandSender sender) {
        return in(this.modes.players().of(sender));
    }

    /** Like {@link #of(CommandSender)}; the main mode for a player who is not here. */
    public MoneyService of(UUID player) {
        return in(this.modes.players().of(player));
    }

    /** The money of the mode a world belongs to. */
    MoneyService ofWorld(String world) {
        return in(this.modes.players().ofWorld(world));
    }

    MoneyDatabase database() {
        return this.database;
    }
    // endregion

    // region Bookings
    /** Gives new money. A player without an account gets one. */
    public CompletableFuture<Booking> deposit(UUID player, long amount, String reason) {
        return deposit(player, amount, reason, BookingRequest.newKey());
    }

    /**
     * Gives new money at most once, in whichever mode: after that, the same key does nothing in any other.
     *
     * @param reason for the log, e.g. {@code mission moon_crystal}
     * @param key up to 150 ASCII characters without spaces, unique for all players, servers and modes; start it with your
     *     plugin and put the player into it, e.g. {@code space:mission:moon_crystal:3:<uuid>}
     */
    public CompletableFuture<Booking> deposit(UUID player, long amount, String reason, String key) {
        return book(BookingRequest.deposit(player, amount, reason, key), () -> true);
    }

    /** Takes money away, all or nothing. */
    public CompletableFuture<Booking> withdraw(UUID player, long amount, String reason) {
        return withdraw(player, amount, reason, BookingRequest.newKey());
    }

    /** Takes money away at most once, see {@link #deposit(UUID, long, String, String)}. */
    public CompletableFuture<Booking> withdraw(UUID player, long amount, String reason, String key) {
        return book(BookingRequest.withdraw(player, amount, reason, key), () -> true);
    }

    /** Moves money from one player to another: both sides or none. */
    public CompletableFuture<Booking> transfer(UUID payer, UUID receiver, long amount, String reason) {
        return transfer(payer, receiver, amount, reason, BookingRequest.newKey());
    }

    /** Moves money at most once, see {@link #deposit(UUID, long, String, String)}. */
    public CompletableFuture<Booking> transfer(UUID payer, UUID receiver, long amount, String reason, String key) {
        return book(new BookingRequest(payer, receiver, amount, reason, key), () -> true);
    }

    /** Sets the balance, 0 is allowed. */
    public CompletableFuture<Booking> set(UUID player, long balance, String reason) {
        if (balance != 0) Amounts.checked(balance);
        return this.database.set(player, balance, reason).thenApply(booking -> remember(player, booking));
    }

    /** Brings money from this mode to the bank of all modes; the player is payer and receiver. */
    public CompletableFuture<Booking> toBank(UUID player, long amount) {
        return this.database
                .moveToBank(player, checkedForBank(amount), BookingRequest.newKey())
                .thenApply(booking -> {
                    this.remember(player, booking.payer());
                    return booking;
                });
    }

    /** Gets money from the bank of all modes to this one; the player is payer and receiver. */
    public CompletableFuture<Booking> fromBank(UUID player, long amount) {
        return this.database
                .moveFromBank(player, checkedForBank(amount), BookingRequest.newKey())
                .thenApply(booking -> {
                    this.remember(player, booking.receiver());
                    return booking;
                });
    }

    private long checkedForBank(long amount) {
        if (!this.settings.bank()) throw new IllegalStateException("There is no bank");
        return Amounts.checked(amount);
    }

    /** @param mayCommit see {@link MoneyDatabase#book} */
    CompletableFuture<Booking> book(BookingRequest request, BooleanSupplier mayCommit) {
        return this.database.book(request, mayCommit).thenApply(booking -> remember(request, booking));
    }

    CompletableFuture<Optional<Booking>> payPlaytime(BookingRequest request, int minutes) {
        return this.database
                .payPlaytime(request, minutes)
                .thenApply(paid -> paid.map(booking -> remember(request, booking)));
    }
    // endregion

    // region Accounts
    /** 0 for a player without an account. */
    public CompletableFuture<Long> balance(UUID player) {
        return this.database.balances(List.of(player)).thenApply(balances -> {
            Balance balance = balances.getOrDefault(player, Balance.NONE);
            this.remember(player, balance);
            return balance.amount();
        });
    }

    /** What the player has on the bank, the same in all modes; 0 without one. */
    public CompletableFuture<Long> onBank(UUID player) {
        if (!this.settings.bank()) return CompletableFuture.completedFuture(0L);
        return this.database.onBank(player).thenApply(Balance::amount);
    }

    public CompletableFuture<Boolean> hasAccount(UUID player) {
        return this.database.balances(List.of(player)).thenApply(balances -> balances.containsKey(player));
    }

    /** Creates the account with a balance of 0, or updates the name of an existing one. */
    public CompletableFuture<Void> open(UUID player, String name) {
        return this.database.open(player, name);
    }

    /** The account by the last known name, ignoring case. */
    public CompletableFuture<Optional<Account>> find(String name) {
        return this.database.find(name);
    }

    /** The players with the most money in this mode, richest first; what is on the bank counts, too. */
    public CompletableFuture<List<Account>> top(int limit) {
        return this.database.top(limit);
    }

    /** See {@link MoneySettings#format}, for prices and bookings. */
    public String format(long amount) {
        return this.settings.format(amount);
    }

    /** See {@link MoneySettings#formatShort}, for balances. */
    public String formatShort(long balance) {
        return this.settings.formatShort(balance);
    }

    /** See {@link MoneySettings#formatBoth}, for balances somebody asks for. */
    public String formatBoth(long balance) {
        return this.settings.formatBoth(balance);
    }

    /** See {@link MoneySettings#text}: {@link #format} for what players see. */
    public Component text(long amount) {
        return this.settings.text(amount);
    }

    /** See {@link MoneySettings#textShort}: {@link #formatShort} for what players see. */
    public Component textShort(long balance) {
        return this.settings.textShort(balance);
    }

    /** See {@link MoneySettings#textBoth}: {@link #formatBoth} for what players see. */
    public Component textBoth(long balance) {
        return this.settings.textBoth(balance);
    }

    public MoneySettings getSettings() {
        return this.settings;
    }

    /** Whether the database was there at the last look; bookings can still fail. */
    public boolean isAvailable() {
        return this.database.isConnected();
    }
    // endregion

    // region Players in this mode
    /** The last known balance of a player on this server; at most a minute behind other servers. */
    Optional<Balance> cached(UUID player) {
        return Optional.ofNullable(this.online.get(player));
    }

    /** Reads the balances of all players on this server and forgets those who left. */
    CompletableFuture<Void> refresh(Collection<UUID> players) {
        this.online.keySet().retainAll(players);
        return this.database
                .balances(players)
                .thenAccept(balances ->
                        balances.forEach((player, balance) -> this.online.merge(player, balance, Balance::newer)));
    }

    /** Reads the balance of a player who just came. */
    CompletableFuture<Void> remember(UUID player) {
        return this.database
                .balances(List.of(player))
                .thenAccept(balances ->
                        this.online.merge(player, balances.getOrDefault(player, Balance.NONE), Balance::newer));
    }

    void forget(UUID player) {
        this.online.remove(player);
    }

    private Booking remember(BookingRequest request, Booking booking) {
        if (request.payer() != null) this.remember(request.payer(), booking.payer());
        if (request.receiver() != null) this.remember(request.receiver(), booking.receiver());
        return booking;
    }

    private Booking remember(UUID player, Booking booking) {
        this.remember(player, booking.payer() == null ? booking.receiver() : booking.payer());
        return booking;
    }

    /** Only updates players who are here. */
    void remember(UUID player, @Nullable Balance balance) {
        if (balance != null) this.online.computeIfPresent(player, (key, old) -> Balance.newer(old, balance));
    }
    // endregion
}
