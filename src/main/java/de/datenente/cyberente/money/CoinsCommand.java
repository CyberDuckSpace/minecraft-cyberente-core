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
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.platform.BedrockPlayers;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * {@code /coins}, {@code /coins see <spieler>}, {@code /coins top}, {@code /coins history}, {@code /coins pay}, {@code /coins withdraw} and, for admins,
 * {@code /coins admin}.
 */
final class CoinsCommand extends Command implements TreeCommand {

    static final String PERMISSION = "cyberente.money";
    static final String OTHERS_PERMISSION = "cyberente.money.others";
    static final String TOP_PERMISSION = "cyberente.money.top";

    private static final String SEE = "see";
    private static final String TOP = "top";
    private static final String PAY = "pay";
    private static final String WITHDRAW = "withdraw";
    private static final String ADMIN = "admin";

    private final MoneyService money;
    private final AccountAnswers answers;
    private final PlayerNames names;
    private final PayCommand pay;
    private final HistoryCommand history;
    private final CoinAdmin admin;
    /** Null if money cannot become an item. */
    private final @Nullable CoinMenu coins;

    private final PlayModes modes;
    private final Messages messages;

    CoinsCommand(
            MoneyService money,
            AccountAnswers answers,
            PlayerNames names,
            PayCommand pay,
            HistoryCommand history,
            CoinAdmin admin,
            @Nullable CoinMenu coins,
            PlayModes modes,
            Messages messages) {
        super(
                "coins",
                messages.raw("command.coins.description"),
                messages.raw("command.coins.usage-own"),
                List.of("money"));
        this.setPermission(PERMISSION);
        this.money = money;
        this.answers = answers;
        this.names = names;
        this.pay = pay;
        this.history = history;
        this.admin = admin;
        this.coins = coins;
        this.modes = modes;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        String word = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (word.equals(PAY) && sender.hasPermission(PayCommand.PERMISSION)) {
            this.pay.execute(sender, PAY, Arrays.copyOfRange(args, 1, args.length));
        } else if (word.equals(WITHDRAW) && this.canWithdraw(sender)) {
            this.withdraw(sender, args);
        } else if (word.equals(HistoryCommand.WORD)) {
            this.history.execute(sender, List.of(args).subList(1, args.length));
        } else if (word.equals(ADMIN) && sender.hasPermission(CoinAdmin.PERMISSION)) {
            this.admin.execute(sender, List.of(args).subList(1, args.length));
        } else {
            this.showBalances(sender, word, args);
        }
        return true;
    }

    private void showBalances(CommandSender sender, String word, String[] args) {
        if (args.length == 0) this.showOwn(sender);
        else if (word.equals(SEE) && args.length == 2) this.showOther(sender, args[1]);
        else if (word.equals(TOP) && args.length == 1) this.showTop(sender);
        else this.usage(sender);
    }

    /** Only what the sender may do. */
    private void usage(CommandSender sender) {
        StringBuilder usage = new StringBuilder(this.getUsage());
        if (sender.hasPermission(OTHERS_PERMISSION)) this.addUsage(usage, "command.coins.usage-others");
        if (sender.hasPermission(TOP_PERMISSION)) this.addUsage(usage, "command.coins.usage-top");
        this.addUsage(usage, "command.coins.usage-history");
        if (sender.hasPermission(PayCommand.PERMISSION)) this.addUsage(usage, "command.coins.usage-pay");
        if (this.canWithdraw(sender)) this.addUsage(usage, "command.coins.usage-withdraw");
        if (sender.hasPermission(CoinAdmin.PERMISSION)) this.addUsage(usage, "command.coins.usage-admin");
        this.messages.send(sender, "common.usage", usage.toString());
    }

    private void addUsage(StringBuilder usage, String messageKey) {
        usage.append(", ").append(this.messages.raw(messageKey));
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
        MoneyService money = this.money.of(player);
        this.answers.answer(sender, money.balance(player.getUniqueId()), balance -> {
            Runnable hints = () -> sender.sendMessage(this.hints(player));
            if (this.hasBank()) {
                this.showWithBank(sender, money, "money.own.bank", player.getUniqueId(), balance, hints);
                return;
            }
            this.messages.send(sender, "money.own", this.money.formatBoth(balance));
            hints.run();
        });
    }

    /** What else there is; Bedrock gets a line for each. */
    private Component hints(Player player) {
        Component history = this.history.hint(player);
        if (!this.canWithdraw(player)) return history;
        Component between = BedrockPlayers.hasBedrockClient(player) ? Component.newline() : Component.space();
        return Component.textOfChildren(history, between, this.coins.hint(player));
    }

    private boolean hasBank() {
        return this.money.getSettings().bank();
    }

    /**
     * @param then after the answer
     * @param before values of the text in front of the balances
     */
    private void showWithBank(
            CommandSender sender,
            MoneyService money,
            String messageKey,
            UUID player,
            long balance,
            Runnable then,
            Object... before) {
        this.answers.answer(sender, money.onBank(player), bank -> {
            List<Object> values = new ArrayList<>(List.of(before));
            values.add(this.money.formatBoth(balance));
            values.add(this.money.formatBoth(bank));
            this.messages.send(sender, messageKey, values.toArray());
            then.run();
        });
    }

    private void showOther(CommandSender sender, String name) {
        if (name.equalsIgnoreCase(sender.getName())) {
            this.showOwn(sender);
            return;
        }
        if (!sender.hasPermission(OTHERS_PERMISSION)) {
            this.messages.send(sender, "money.own-only");
            return;
        }
        MoneyService money = this.money.of(sender);
        // The sender may be in another mode than the other player
        Runnable whose = () -> {
            if (this.modes.isSplit()) this.messages.send(sender, "money.of-mode", this.modes.name(money.mode()));
        };
        this.answers.find(sender, money, name, account -> {
            if (this.hasBank()) {
                this.showWithBank(
                        sender, money, "money.other.bank", account.player(), account.balance(), whose, name(account));
            } else {
                this.messages.send(sender, "money.other", name(account), this.money.formatBoth(account.balance()));
                whose.run();
            }
        });
    }

    private Component name(Account account) {
        return this.names.of(account.player(), account.name());
    }

    /** Of the mode the sender is in. */
    private void showTop(CommandSender sender) {
        if (!sender.hasPermission(TOP_PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        MoneyService money = this.money.of(sender);
        this.answers.answer(
                sender,
                money.top(this.money.getSettings().topLimit()),
                accounts -> this.showTop(sender, money.mode(), accounts));
    }

    private void showTop(CommandSender sender, PlayMode mode, List<Account> accounts) {
        if (accounts.isEmpty()) {
            this.messages.send(sender, "money.top.empty");
            return;
        }
        sender.sendMessage(new ChatList(this.messages).title(this.topTitle(mode)));
        int place = 1;
        for (Account account : accounts) {
            this.messages.send(
                    sender, "money.top.entry", place++, name(account), this.money.formatShort(account.balance()));
        }
    }

    /** What counts: the mode if there are several, and the bank. */
    private Component topTitle(PlayMode mode) {
        Component title = this.modes.isSplit()
                ? this.messages.text("money.top.header-mode", this.modes.name(mode))
                : this.messages.text("money.top.header");
        if (!this.hasBank()) return title;
        return title.appendSpace().append(this.messages.text("money.top.with-bank"));
    }
    // endregion

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        LiteralArgumentBuilder<CommandSourceStack> payTo = nodes.literal(PAY, PayCommand.PERMISSION);
        this.pay.arguments(payTo, nodes);
        root.then(payTo);
        this.history.arguments(root, nodes);
        LiteralArgumentBuilder<CommandSourceStack> manage = nodes.literal(ADMIN, CoinAdmin.PERMISSION);
        this.admin.arguments(manage, nodes);
        root.then(manage);
        root.then(nodes.literal(TOP, TOP_PERMISSION));
        if (this.coins != null) {
            root.then(
                    nodes.literal(WITHDRAW, CoinDesk.PERMISSION).then(nodes.number("betrag", 1, CoinItems.MAX_AMOUNT)));
        }
        root.then(nodes.literal(SEE, OTHERS_PERMISSION).then(nodes.player("spieler")));
    }
}
