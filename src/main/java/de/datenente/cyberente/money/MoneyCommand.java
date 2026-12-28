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
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/** {@code /money [spieler|top]}, {@code /money withdraw [betrag]} and, for admins, {@code /money give|take|set <spieler> <betrag>}. */
final class MoneyCommand extends Command implements TreeCommand {

    static final String PERMISSION = "cyberente.money";
    static final String OTHERS_PERMISSION = "cyberente.money.others";
    static final String MANAGE_PERMISSION = "cyberente.money.manage";

    private static final String TOP = "top";
    private static final String WITHDRAW = "withdraw";

    private final Logger logger;
    private final MoneyService money;
    private final AccountLookup accounts;
    private final PlayerNames names;
    /** Null if money cannot become an item. */
    private final @Nullable CoinMenu coins;

    private final Messages messages;

    /** What an admin can do with an account. */
    private enum Change {
        GIVE(1, "money.admin.given") {
            @Override
            CompletableFuture<Booking> book(MoneyService money, Account account, long amount, String reason) {
                return money.deposit(account.player(), amount, reason);
            }
        },
        TAKE(1, "money.admin.taken") {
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

    MoneyCommand(
            Logger logger,
            MoneyService money,
            AccountLookup accounts,
            PlayerNames names,
            @Nullable CoinMenu coins,
            Messages messages) {
        super(
                "money",
                messages.raw("command.money.description"),
                messages.raw("command.money.usage"),
                List.of("coins"));
        this.setPermission(PERMISSION);
        this.logger = logger;
        this.money = money;
        this.accounts = accounts;
        this.names = names;
        this.coins = coins;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length > 0 && args[0].equalsIgnoreCase(WITHDRAW) && this.canWithdraw(sender)) {
            this.withdraw(sender, args);
            return true;
        }
        switch (args.length) {
            case 0 -> this.showOwn(sender);
            case 1 -> this.showOther(sender, args[0]);
            case 3 -> this.change(sender, args[0], args[1], args[2]);
            default -> this.usage(sender);
        }
        return true;
    }

    private void usage(CommandSender sender) {
        boolean manages = sender.hasPermission(MANAGE_PERMISSION);
        String usage = manages ? this.messages.raw("command.money.usage-manage") : this.getUsage();
        if (this.canWithdraw(sender)) usage += " " + this.messages.raw("command.money.usage-withdraw");
        this.messages.send(sender, "common.usage", usage);
    }

    // region Money as an item
    private boolean canWithdraw(CommandSender sender) {
        return this.coins != null && sender.hasPermission(CoinDesk.PERMISSION);
    }

    private void withdraw(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return;
        }
        switch (args.length) {
            case 1 -> this.coins.open(player);
            case 2 -> this.coins.withdraw(player, args[1]);
            default -> this.usage(sender);
        }
    }
    // endregion

    // region Balance and top list
    private void showOwn(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            this.usage(sender);
            return;
        }
        answer(sender, this.money.balance(player.getUniqueId()), balance -> {
            if (this.hasBank()) this.showWithBank(sender, "money.own.bank", player.getUniqueId(), balance);
            else this.messages.send(sender, "money.own", this.money.format(balance));
            if (this.canWithdraw(sender)) sender.sendMessage(this.coins.hint(player));
        });
    }

    private boolean hasBank() {
        return this.money.getSettings().bank();
    }

    private void showWithBank(CommandSender sender, String messageKey, UUID player, long balance, Object... before) {
        answer(sender, this.money.onBank(player), bank -> {
            List<Object> values = new ArrayList<>(List.of(before));
            values.add(this.money.format(balance));
            values.add(this.money.format(bank));
            this.messages.send(sender, messageKey, values.toArray());
        });
    }

    private void showOther(CommandSender sender, String name) {
        boolean isTop = name.equalsIgnoreCase(TOP);
        if (!isTop && name.equalsIgnoreCase(sender.getName())) {
            this.showOwn(sender);
            return;
        }
        if (!sender.hasPermission(OTHERS_PERMISSION)) {
            this.messages.send(sender, "money.own-only");
            return;
        }
        if (isTop) {
            answer(
                    sender,
                    this.money.top(this.money.getSettings().topLimit()),
                    accounts -> this.showTop(sender, accounts));
            return;
        }
        this.find(sender, name, account -> {
            if (this.hasBank()) {
                this.showWithBank(sender, "money.other.bank", account.player(), account.balance(), name(account));
            } else {
                this.messages.send(sender, "money.other", name(account), this.money.format(account.balance()));
            }
        });
    }

    private Component name(Account account) {
        return this.names.of(account.player(), account.name());
    }

    private void showTop(CommandSender sender, List<Account> accounts) {
        if (accounts.isEmpty()) {
            this.messages.send(sender, "money.top.empty");
            return;
        }
        sender.sendMessage(new ChatList(this.messages).title(this.messages.text("money.top.header")));
        int place = 1;
        for (Account account : accounts) {
            this.messages.send(sender, "money.top.entry", place++, name(account), this.money.format(account.balance()));
        }
    }
    // endregion

    // region Admins
    private void change(CommandSender sender, String word, String name, String amountText) {
        Optional<Change> known = Change.of(word);
        if (known.isEmpty() || !sender.hasPermission(MANAGE_PERMISSION)) {
            this.usage(sender);
            return;
        }
        Change change = known.get();
        OptionalLong amount = Amounts.parse(amountText, change.min);
        if (amount.isEmpty()) {
            this.messages.send(sender, "money.bad-amount", amountText);
            return;
        }
        String reason = change.word() + " by " + sender.getName();
        this.find(
                sender,
                name,
                account -> answer(
                        sender,
                        change.book(this.money, account, amount.getAsLong(), reason),
                        booking -> this.changed(sender, change, account, amount.getAsLong(), booking)));
    }

    private void changed(CommandSender sender, Change change, Account account, long amount, Booking booking) {
        String balance = this.money.format(booking.balance());
        switch (booking.status()) {
            case NOT_ENOUGH -> this.messages.send(sender, "money.other", account.name(), balance);
            case ACCOUNT_FULL -> this.messages.send(sender, "money.account-full", account.name());
            case BOOKED, ALREADY_BOOKED -> {
                this.logger.info(sender.getName() + ": money " + change.word() + " " + account.name() + " " + amount
                        + ", balance " + booking.balance());
                this.messages.send(sender, change.messageKey, account.name(), this.money.format(amount), balance);
            }
        }
    }
    // endregion

    // region Answers
    private void find(CommandSender sender, String name, Consumer<Account> then) {
        answer(
                sender,
                this.accounts.find(name),
                found -> found.ifPresentOrElse(then, () -> this.messages.send(sender, "stats.never-joined", name)));
    }

    private <T> void answer(CommandSender sender, CompletableFuture<T> result, Consumer<T> then) {
        result.whenComplete((value, error) -> {
            if (error == null) then.accept(value);
            else this.messages.send(sender, "common.database-unavailable");
        });
    }
    // endregion

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (Change change : Change.values()) {
            root.then(nodes.literal(change.word(), MANAGE_PERMISSION)
                    .then(nodes.player("spieler").then(nodes.number("betrag", change.min, Amounts.MAX))));
        }
        root.then(nodes.literal(TOP, OTHERS_PERMISSION));
        if (this.coins != null) {
            root.then(
                    nodes.literal(WITHDRAW, CoinDesk.PERMISSION).then(nodes.number("betrag", 1, CoinItems.MAX_AMOUNT)));
        }
        root.then(nodes.player("spieler").requires(source -> source.getSender().hasPermission(OTHERS_PERMISSION)));
    }
}
