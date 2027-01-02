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
import de.datenente.cyberente.names.PlayerNames;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;

/** Says what a booking was for. The log has short English words, some from other plugins. */
final class BookingTexts {

    /** Name of the console in {@code CommandSender#getName}. */
    private static final String CONSOLE = "CONSOLE";

    /** Would break the line or change its colors in the chat of the client. */
    private static final Pattern UNSAFE = Pattern.compile("[\\p{Cntrl}\\u00A7\\u2028\\u2029]");

    private final PlayerNames names;
    private final Messages messages;

    /** Reasons of CyberEnte and Space. */
    private enum Known {
        START("start", "money.history.start"),
        DAILY("daily", "money.history.daily"),
        PLAYTIME("playtime", "money.history.playtime"),
        MERGED(PocketMerge.REASON, "money.history.merged"),
        PLUGIN("vault", "money.history.plugin"),
        BANK_DEPOSIT(MoneyDatabase.TO_BANK, "money.history.bank-deposit"),
        BANK_WITHDRAW(MoneyDatabase.FROM_BANK, "money.history.bank-withdraw"),
        COIN_WITHDRAW(CoinIssue.WITHDRAW, "money.history.coin-withdraw"),
        COIN_REDEEM(CoinItems.REDEEM, "money.history.coin-redeem"),
        COIN_RETURN(CoinItems.RETURN, "money.history.coin-return"),
        MISSIONS("space missions", "money.history.missions"),
        SHOP("space shop", "money.history.shop"),
        SALE("space sell", "money.history.sale"),
        FLAG_SHOP("space flag_shop", "money.history.flag-shop"),
        TOWN_PAINT("space town_paint", "money.history.town-paint"),
        STATION_CHEST("space station chest", "money.history.station-chest"),
        RACE_STAKE("Race stake", "money.history.race-stake"),
        RACE_CANCELLED("Race cancelled", "money.history.race-cancelled"),
        RACE_WON("Race won", "money.history.race-won"),
        ROUND_STAKE("Round stake", "money.history.round-stake"),
        ROUND_CANCELLED("Round cancelled", "money.history.round-cancelled"),
        ROUND_WON("Round won", "money.history.round-won"),
        STORAGE("space storage", "money.history.storage"),
        SUIT_BENCH("space suit_bench", "money.history.suit-bench"),
        AUCTION_PURCHASE("auction purchase", "money.history.auction-purchase"),
        AUCTION_SALE("auction sale", "money.history.auction-sale"),
        ORDER("pickup order", "money.history.order"),
        ORDER_WAGE("pickup order wage", "money.history.order-wage"),
        ORDER_REFUND("pickup order refund", "money.history.order-refund");

        private static final Map<String, Known> BY_REASON =
                Arrays.stream(values()).collect(Collectors.toMap(known -> known.reason, Function.identity()));

        private final String reason;
        private final String messageKey;

        Known(String reason, String messageKey) {
            this.reason = reason;
            this.messageKey = messageKey;
        }
    }

    /** Reasons that end with the name of an admin, see {@link CoinAdmin}. */
    private enum ByAdmin {
        ADD("add by ", "money.history.added"),
        REMOVE("remove by ", "money.history.removed"),
        SET("set by ", "money.history.set");

        private final String start;
        private final String messageKey;

        ByAdmin(String start, String messageKey) {
            this.start = start;
            this.messageKey = messageKey;
        }
    }

    BookingTexts(PlayerNames names, Messages messages) {
        this.names = names;
        this.messages = messages;
    }

    Component of(HistoryEntry entry) {
        String reason = entry.reason();
        if (reason.equals(PayCommand.REASON)) {
            return this.messages.text(
                    entry.incoming() ? "money.history.pay-received" : "money.history.pay-sent", other(entry));
        }
        Component text = reason.startsWith(BookingRequest.UNDO)
                ? this.messages.text("money.history.undone", text(reason.substring(BookingRequest.UNDO.length())))
                : text(reason);
        if (entry.other() == null) return text;
        return this.messages.text(
                entry.incoming() ? "money.history.from-player" : "money.history.to-player", text, other(entry));
    }

    private Component text(String reason) {
        Known known = Known.BY_REASON.get(reason);
        if (known != null) return this.messages.text(known.messageKey);
        for (ByAdmin change : ByAdmin.values()) {
            if (reason.startsWith(change.start)) {
                return this.messages.text(change.messageKey, admin(reason.substring(change.start.length())));
            }
        }
        String shown = safe(reason);
        return shown.isEmpty() ? this.messages.text("money.history.unknown") : Component.text(shown);
    }

    private Component admin(String name) {
        return name.equals(CONSOLE) ? this.messages.text("money.history.console") : Component.text(safe(name));
    }

    private Component other(HistoryEntry entry) {
        if (entry.other() == null || entry.otherName() == null) return this.messages.text("money.history.no-name");
        return this.names.of(entry.other(), entry.otherName());
    }

    private static String safe(String stored) {
        return UNSAFE.matcher(stored).replaceAll("").strip();
    }
}
