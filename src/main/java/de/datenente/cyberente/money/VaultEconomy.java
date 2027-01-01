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

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * The money for all plugins that use Vault (or VaultUnlocked, which has the same interface). Only loaded if Vault is
 * installed.
 *
 * <p>Vault wants an answer at once, the money is in a database. So:
 *
 * <ul>
 *   <li>Every deposit and withdrawal waits for the database, also on the main thread: usually a few milliseconds, at
 *       most two times {@link BlockingMoney#WAIT}. {@code SUCCESS} always means that the money is really moved. After a
 *       timeout nothing was moved, and everything is refused for {@link BlockingMoney#REST}.
 *   <li>Balances of players on this server come from memory and can be up to a minute behind other servers. That is only
 *       a display: the withdrawal itself is decided by the database.
 *   <li>Balances of other players are read from the database with the same limit. Without an answer they are 0.
 *   <li>Only whole amounts; others are refused instead of rounded. An amount of 0 is a success without a booking.
 *   <li>No banks. Each {@code PlayMode} has its own balance: with a world that of its mode, else the mode the player is in,
 *       and the main mode for who is not here.
 * </ul>
 */
final class VaultEconomy implements Economy {

    private static final String NAME = "CyberEnte";
    private static final String REASON = "vault";
    private static final String NO_DATABASE = "The database is not available";
    private static final String NO_PLAYER = "Unknown player";
    private static final String NO_WHOLE_NUMBER = "Only whole amounts from 0 to " + Amounts.MAX;
    private static final EconomyResponse NO_BANKS =
            new EconomyResponse(0, 0, ResponseType.NOT_IMPLEMENTED, NAME + " has no banks");

    private final MoneyService money;
    private final BlockingMoney blocking;

    VaultEconomy(MoneyService money, BlockingMoney blocking) {
        this.money = money;
        this.blocking = blocking;
    }

    // region Currency
    @Override
    public boolean isEnabled() {
        return this.money.isAvailable();
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public int fractionalDigits() {
        return 0;
    }

    @Override
    public String format(double amount) {
        return this.money.format((long) amount);
    }

    @Override
    public String currencyNamePlural() {
        return this.money.getSettings().currency();
    }

    @Override
    public String currencyNameSingular() {
        return this.money.getSettings().currency();
    }
    // endregion

    // region Accounts
    /** @param world {@code null} for the one the player is in */
    private MoneyService money(UUID player, @Nullable String world) {
        return world == null ? this.money.of(player) : this.money.ofWorld(world);
    }

    private boolean hasAccount(@Nullable UUID player, @Nullable String world) {
        if (player == null) return false;
        MoneyService money = money(player, world);
        if (money.cached(player).isPresent()) return true;
        return this.blocking.read(() -> money.hasAccount(player)).orElse(false);
    }

    private double balance(@Nullable UUID player, @Nullable String world) {
        return player == null ? 0 : this.balance(player, money(player, world));
    }

    private double balance(UUID player, MoneyService money) {
        Optional<Balance> cached = money.cached(player);
        if (cached.isPresent()) return cached.get().amount();
        return this.blocking.read(() -> money.balance(player)).orElse(0L);
    }

    private boolean create(@Nullable UUID player, @Nullable String name, @Nullable String world) {
        if (player == null || name == null) return false;
        return this.hasAccount(player, world)
                || this.blocking
                        .read(() -> money(player, world).open(player, name).thenApply(opened -> true))
                        .orElse(false);
    }

    /** Players without an account are unknown: Vault only gives the name, and Mojang is not asked for it. */
    private @Nullable UUID player(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online.getUniqueId();
        return this.blocking
                .read(() -> this.money.find(name))
                .flatMap(found -> found)
                .map(Account::player)
                .orElse(null);
    }

    @Override
    public boolean hasAccount(OfflinePlayer player) {
        return this.hasAccount(player, null);
    }

    @Override
    public double getBalance(OfflinePlayer player) {
        return this.getBalance(player, null);
    }

    @Override
    public boolean has(OfflinePlayer player, double amount) {
        return this.getBalance(player) >= amount;
    }

    @Override
    public boolean createPlayerAccount(OfflinePlayer player) {
        return this.createPlayerAccount(player, null);
    }
    // endregion

    // region Bookings
    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, double amount) {
        return this.withdrawPlayer(player, null, amount);
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, double amount) {
        return this.depositPlayer(player, null, amount);
    }

    private EconomyResponse withdraw(@Nullable UUID player, @Nullable String world, double amount) {
        return this.book(
                player,
                world,
                amount,
                whole -> BookingRequest.withdraw(player, whole, REASON, BookingRequest.newKey()));
    }

    private EconomyResponse deposit(@Nullable UUID player, @Nullable String world, double amount) {
        return this.book(
                player, world, amount, whole -> BookingRequest.deposit(player, whole, REASON, BookingRequest.newKey()));
    }

    /** Makes the request for a checked amount. */
    @FunctionalInterface
    private interface Request {
        BookingRequest of(long amount);
    }

    private EconomyResponse book(@Nullable UUID player, @Nullable String world, double amount, Request request) {
        if (player == null) return failure(0, NO_PLAYER);
        // Once: the booking and the balance are of the same mode
        MoneyService money = money(player, world);
        OptionalLong whole = Amounts.whole(amount);
        if (whole.isEmpty()) return failure(this.balance(player, money), NO_WHOLE_NUMBER);
        if (whole.getAsLong() == 0)
            return new EconomyResponse(0, this.balance(player, money), ResponseType.SUCCESS, null);
        Optional<Booking> booking = this.blocking.book(money, request.of(whole.getAsLong()));
        if (booking.isEmpty()) return failure(0, NO_DATABASE);
        long balance = booking.get().balance();
        if (!booking.get().isDone())
            return failure(balance, booking.get().status().name());
        return new EconomyResponse(whole.getAsLong(), balance, ResponseType.SUCCESS, null);
    }

    private static EconomyResponse failure(double balance, String message) {
        return new EconomyResponse(0, balance, ResponseType.FAILURE, message);
    }
    // endregion

    // region By name, deprecated in Vault but still used
    @Override
    @Deprecated
    public boolean hasAccount(String playerName) {
        return this.hasAccount(this.player(playerName), null);
    }

    @Override
    @Deprecated
    public double getBalance(String playerName) {
        return this.balance(this.player(playerName), (String) null);
    }

    @Override
    @Deprecated
    public boolean has(String playerName, double amount) {
        return this.getBalance(playerName) >= amount;
    }

    @Override
    @Deprecated
    public EconomyResponse withdrawPlayer(String playerName, double amount) {
        return this.withdraw(this.player(playerName), null, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse depositPlayer(String playerName, double amount) {
        return this.deposit(this.player(playerName), null, amount);
    }

    @Override
    @Deprecated
    public boolean createPlayerAccount(String playerName) {
        return this.create(this.player(playerName), playerName, null);
    }
    // endregion

    // region Per world: the balance of its mode
    @Override
    @Deprecated
    public boolean hasAccount(String playerName, String worldName) {
        return this.hasAccount(this.player(playerName), worldName);
    }

    @Override
    public boolean hasAccount(OfflinePlayer player, String worldName) {
        return this.hasAccount(player.getUniqueId(), worldName);
    }

    @Override
    @Deprecated
    public double getBalance(String playerName, String world) {
        return this.balance(this.player(playerName), world);
    }

    @Override
    public double getBalance(OfflinePlayer player, String world) {
        return this.balance(player.getUniqueId(), world);
    }

    @Override
    @Deprecated
    public boolean has(String playerName, String worldName, double amount) {
        return this.getBalance(playerName, worldName) >= amount;
    }

    @Override
    public boolean has(OfflinePlayer player, String worldName, double amount) {
        return this.getBalance(player, worldName) >= amount;
    }

    @Override
    @Deprecated
    public EconomyResponse withdrawPlayer(String playerName, String worldName, double amount) {
        return this.withdraw(this.player(playerName), worldName, amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, String worldName, double amount) {
        return this.withdraw(player.getUniqueId(), worldName, amount);
    }

    @Override
    @Deprecated
    public EconomyResponse depositPlayer(String playerName, String worldName, double amount) {
        return this.deposit(this.player(playerName), worldName, amount);
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, String worldName, double amount) {
        return this.deposit(player.getUniqueId(), worldName, amount);
    }

    @Override
    @Deprecated
    public boolean createPlayerAccount(String playerName, String worldName) {
        return this.create(this.player(playerName), playerName, worldName);
    }

    @Override
    public boolean createPlayerAccount(OfflinePlayer player, String worldName) {
        return this.create(player.getUniqueId(), player.getName(), worldName);
    }
    // endregion

    // region Banks: none
    @Override
    public boolean hasBankSupport() {
        return false;
    }

    @Override
    @Deprecated
    public EconomyResponse createBank(String name, String player) {
        return NO_BANKS;
    }

    @Override
    public EconomyResponse createBank(String name, OfflinePlayer player) {
        return NO_BANKS;
    }

    @Override
    public EconomyResponse deleteBank(String name) {
        return NO_BANKS;
    }

    @Override
    public EconomyResponse bankBalance(String name) {
        return NO_BANKS;
    }

    @Override
    public EconomyResponse bankHas(String name, double amount) {
        return NO_BANKS;
    }

    @Override
    public EconomyResponse bankWithdraw(String name, double amount) {
        return NO_BANKS;
    }

    @Override
    public EconomyResponse bankDeposit(String name, double amount) {
        return NO_BANKS;
    }

    @Override
    @Deprecated
    public EconomyResponse isBankOwner(String name, String playerName) {
        return NO_BANKS;
    }

    @Override
    public EconomyResponse isBankOwner(String name, OfflinePlayer player) {
        return NO_BANKS;
    }

    @Override
    @Deprecated
    public EconomyResponse isBankMember(String name, String playerName) {
        return NO_BANKS;
    }

    @Override
    public EconomyResponse isBankMember(String name, OfflinePlayer player) {
        return NO_BANKS;
    }

    @Override
    public List<String> getBanks() {
        return List.of();
    }
    // endregion
}
