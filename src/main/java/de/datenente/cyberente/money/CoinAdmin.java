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

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModes;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

/** {@code /coins admin add|set|remove <spieler> <betrag>}, in the mode of whoever does it; the console in the main one. */
final class CoinAdmin {

    static final String PERMISSION = "cyberente.money.manage";

    private final Logger logger;
    private final MoneyService money;
    private final AccountAnswers answers;
    private final PlayModes modes;
    private final Messages messages;

    /** What an admin can do with an account. */
    private enum Change {
        ADD(1, "money.admin.given") {
            @Override
            CompletableFuture<Booking> book(MoneyService money, Account account, long amount, String reason) {
                return money.deposit(account.player(), amount, reason);
            }
        },
        REMOVE(1, "money.admin.taken") {
            @Override
            CompletableFuture<Booking> book(MoneyService money, Account account, long amount, String reason) {
                return money.withdraw(account.player(), amount, reason);
            }
        },
        SET(0, "money.admin.set") {
            @Override
            CompletableFuture<Booking> book(MoneyService money, Account account, long amount, String reason) {
                return money.set(account.player(), amount, reason);
            }
        };

        private final long min;
        private final String messageKey;

        Change(long min, String messageKey) {
            this.min = min;
            this.messageKey = messageKey;
        }

        abstract CompletableFuture<Booking> book(MoneyService money, Account account, long amount, String reason);

        String word() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Optional<Change> of(String word) {
            for (Change change : values()) {
                if (change.word().equalsIgnoreCase(word)) return Optional.of(change);
            }
            return Optional.empty();
        }
    }

    CoinAdmin(Logger logger, MoneyService money, AccountAnswers answers, PlayModes modes, Messages messages) {
        this.logger = logger;
        this.money = money;
        this.answers = answers;
        this.modes = modes;
        this.messages = messages;
    }

    /** @param words what to do, the player and the amount */
    void execute(CommandSender sender, List<String> words) {
        Change change = words.size() == 3 ? Change.of(words.getFirst()).orElse(null) : null;
        if (change == null) {
            this.messages.send(sender, "common.usage", this.messages.raw("command.coins.usage-admin"));
            return;
        }
        OptionalLong amount = Amounts.parse(words.get(2), change.min);
        if (amount.isEmpty()) {
            this.messages.send(sender, "money.bad-amount", words.get(2));
            return;
        }
        String reason = change.word() + " by " + sender.getName();
        MoneyService money = this.money.of(sender);
        this.answers.find(
                sender,
                money,
                words.get(1),
                account -> this.answers.answer(
                        sender,
                        change.book(money, account, amount.getAsLong(), reason),
                        booking -> this.changed(sender, money.mode(), change, account, amount.getAsLong(), booking)));
    }

    private void changed(
            CommandSender sender, PlayMode mode, Change change, Account account, long amount, Booking booking) {
        Component balance = this.money.textBoth(booking.balance());
        switch (booking.status()) {
            case NOT_ENOUGH -> this.messages.send(sender, "money.other", account.name(), balance);
            case ACCOUNT_FULL -> this.messages.send(sender, "money.account-full", account.name());
            case BOOKED, ALREADY_BOOKED -> {
                this.logger.info(sender.getName() + ": money " + change.word() + " " + account.name() + " " + amount
                        + ", balance " + booking.balance() + ", mode " + mode.id());
                this.messages.send(sender, change.messageKey, account.name(), this.money.text(amount), balance);
                if (this.modes.isSplit()) this.messages.send(sender, "money.of-mode", this.modes.name(mode));
            }
        }
    }

    void arguments(LiteralArgumentBuilder<CommandSourceStack> admin, Nodes nodes) {
        for (Change change : Change.values()) {
            admin.then(nodes.literal(change.word())
                    .then(nodes.player("spieler").then(nodes.number("betrag", change.min, Amounts.MAX))));
        }
    }
}
