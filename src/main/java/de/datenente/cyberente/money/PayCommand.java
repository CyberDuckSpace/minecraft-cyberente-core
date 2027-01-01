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
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModes;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.OptionalLong;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /pay <spieler> <betrag>}, also as {@code /coins pay}: gives own money to another player, also if they are offline.
 * The money stays in the mode of the payer: whoever gets it has it there.
 */
final class PayCommand extends Command implements TreeCommand {

    static final String PERMISSION = "cyberente.pay";

    static final String REASON = "pay";

    private final MoneyService money;
    private final AccountAnswers answers;
    private final MoneyEarnings.Notice notice;
    private final PlayModes modes;
    private final Messages messages;

    PayCommand(
            MoneyService money,
            AccountAnswers answers,
            MoneyEarnings.Notice notice,
            PlayModes modes,
            Messages messages) {
        super("pay", messages.raw("command.pay.description"), messages.raw("command.pay.usage"), List.of());
        this.setPermission(PERMISSION);
        this.money = money;
        this.answers = answers;
        this.notice = notice;
        this.modes = modes;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player payer)) {
            this.messages.send(sender, "common.player-only");
            return true;
        }
        if (args.length != 2) {
            this.messages.send(payer, "common.usage", this.getUsage());
            return true;
        }
        String name = args[0];
        OptionalLong amount = Amounts.parse(args[1], 1);
        if (amount.isEmpty()) {
            this.messages.send(payer, "money.bad-amount", args[1]);
            return true;
        }
        MoneyService money = this.money.of(payer);
        this.answers.find(payer, money, name, receiver -> {
            if (receiver.player().equals(payer.getUniqueId())) this.messages.send(payer, "money.pay.self");
            else this.pay(payer, money, receiver, amount.getAsLong());
        });
        return true;
    }

    private void pay(Player payer, MoneyService money, Account receiver, long amount) {
        this.answers.answer(
                payer,
                money.transfer(payer.getUniqueId(), receiver.player(), amount, REASON),
                booking -> this.paid(payer, money.mode(), receiver, amount, booking));
    }

    private void paid(Player payer, PlayMode mode, Account receiver, long amount, Booking booking) {
        Component text = this.money.text(amount);
        switch (booking.status()) {
            case NOT_ENOUGH -> this.messages.send(payer, "money.not-enough", this.money.textBoth(booking.balance()));
            case ACCOUNT_FULL -> this.messages.send(payer, "money.account-full", receiver.name());
            case BOOKED, ALREADY_BOOKED -> {
                this.messages.send(
                        payer, "money.pay.sent", receiver.name(), text, this.money.textShort(booking.balance()));
                if (this.modes.of(receiver.player()).equals(mode)) {
                    this.notice.send(receiver.player(), "money.pay.received", payer.getName(), text);
                    return;
                }
                String where = this.modes.name(mode);
                this.messages.send(payer, "money.pay.sent-other-mode", receiver.name(), where);
                this.notice.send(receiver.player(), "money.pay.received-other-mode", payer.getName(), text, where);
            }
        }
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.player("spieler").then(nodes.number("betrag", 1, Amounts.MAX)));
    }
}
