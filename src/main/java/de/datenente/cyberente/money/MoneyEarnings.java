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
import de.datenente.cyberente.utils.TimeFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Money that comes by itself in one mode: starting balance, daily reward and playtime. Starting balance and daily reward have a
 * fixed key per player (and day), the minutes of playtime are in the database. So a restart never pays twice, and
 * a second server only if each has its own money ({@link MoneySettings#bank()}). Each mode pays for the time in it.
 */
final class MoneyEarnings {

    /** Tells a player about money, if he is here. */
    @FunctionalInterface
    interface Notice {
        void send(UUID player, String messageKey, Object... values);
    }

    private final MoneyService money;
    private final MoneyDatabase database;
    private final MoneySettings settings;
    /** Its zone decides when a day begins. */
    private final Clock clock;

    private final Notice notice;

    /** With a bank every server pays itself, and every mode always does. */
    private final String keyPrefix;

    /** The day for which a player in this mode has everything, so the database is only asked once. */
    private final Map<UUID, LocalDate> settled = new ConcurrentHashMap<>();

    /** @param server name of this server */
    MoneyEarnings(MoneyService money, MoneyDatabase database, String server, Clock clock, Notice notice) {
        this.money = money;
        this.database = database;
        this.settings = money.getSettings();
        PlayMode mode = money.mode();
        this.keyPrefix = (this.settings.bank() ? server + ":" : "") + (mode.isMain() ? "" : mode.suffix() + ":");
        this.clock = clock;
        this.notice = notice;
    }

    /** Opens the account and pays starting balance and daily reward if they are due. */
    CompletableFuture<Void> greet(UUID player, String name) {
        LocalDate today = LocalDate.now(this.clock);
        return this.money
                .open(player, name)
                .thenCompose(opened -> this.once(
                        player,
                        this.settings.startingBalance(),
                        "start",
                        "start:" + this.keyPrefix + player,
                        "money.earned.first"))
                .thenCompose(paid -> this.once(
                        player,
                        this.settings.dailyReward(),
                        "daily",
                        "daily:" + today + ":" + this.keyPrefix + player,
                        "money.earned.daily"))
                .thenCompose(paid -> this.money.remember(player))
                .thenRun(() -> this.settled.put(player, today));
    }

    private CompletableFuture<Void> once(UUID player, long amount, String reason, String key, String messageKey) {
        if (amount == 0) return CompletableFuture.completedFuture(null);
        return this.money.deposit(player, amount, reason, key).thenAccept(booking -> {
            if (booking.status() == Booking.Status.BOOKED) {
                this.notice.send(player, messageKey, this.settings.format(amount));
            }
        });
    }

    void left(UUID player) {
        this.settled.remove(player);
        this.money.forget(player);
    }

    /**
     * Once a minute: counts playtime, pays what is due, also the daily reward after midnight or after the database was
     * gone.
     *
     * @param online everybody in this mode
     * @param active those who are not AFK, with their names
     */
    void minute(Collection<UUID> online, Map<UUID, String> active) {
        // No warning every minute, the connection check already logs it
        if (!this.money.isAvailable()) return;
        this.money.refresh(online);
        LocalDate today = LocalDate.now(this.clock);
        active.forEach((player, name) -> {
            if (!today.equals(this.settled.get(player))) this.greet(player, name);
        });
        if (this.settings.playtimeReward() == 0 || active.isEmpty()) return;
        this.database
                .addMinute(active.keySet(), this.settings.playtimeMinutes())
                .thenAccept(due -> due.forEach(this::payPlaytime));
    }

    private void payPlaytime(UUID player) {
        int amount = this.settings.playtimeReward();
        int minutes = this.settings.playtimeMinutes();
        this.money
                .payPlaytime(BookingRequest.deposit(player, amount, "playtime", BookingRequest.newKey()), minutes)
                .thenAccept(paid -> paid.filter(booking -> booking.status() == Booking.Status.BOOKED)
                        .ifPresent(booking -> this.notice.send(
                                player,
                                "money.earned.playtime",
                                this.settings.format(amount),
                                TimeFormat.minutes(minutes))));
    }
}
