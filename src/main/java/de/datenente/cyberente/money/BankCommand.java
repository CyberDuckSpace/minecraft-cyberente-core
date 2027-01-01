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
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /bank} and {@code /bank deposit|withdraw <betrag|all>}. */
final class BankCommand extends Command implements TreeCommand {

    private static final String ALL = "all";

    private final BankMenu bank;
    private final Messages messages;

    BankCommand(BankMenu bank, Messages messages) {
        super("bank", messages.raw("command.bank.description"), messages.raw("command.bank.usage"), List.of());
        this.setPermission(BankMenu.PERMISSION);
        this.bank = bank;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
        } else if (args.length == 0) {
            this.bank.open(player);
        } else {
            this.move(player, args);
        }
        return true;
    }

    // region Moves
    private void move(Player player, String[] args) {
        for (BankMenu.Move move : BankMenu.Move.values()) {
            if (args.length == 2 && word(move).equalsIgnoreCase(args[0])) {
                this.move(player, move, args[1]);
                return;
            }
        }
        this.messages.send(player, "common.usage", this.getUsage());
    }

    private void move(Player player, BankMenu.Move move, String amountText) {
        if (amountText.equalsIgnoreCase(ALL)) {
            this.answer(player, this.bank.bookAll(player, move));
            return;
        }
        OptionalLong amount = Amounts.parse(amountText, 1);
        if (amount.isEmpty()) this.messages.send(player, "money.bad-amount", amountText);
        else this.answer(player, this.bank.book(player, move, amount.getAsLong()));
    }

    private void answer(Player player, CompletableFuture<Component> answer) {
        answer.whenComplete((text, error) -> {
            if (error == null) player.sendMessage(this.messages.shownTo(player, text));
            else this.messages.send(player, "common.database-unavailable");
        });
    }

    private static String word(BankMenu.Move move) {
        return move.name().toLowerCase(Locale.ROOT);
    }
    // endregion

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (BankMenu.Move move : BankMenu.Move.values()) {
            root.then(nodes.literal(word(move)).then(nodes.literal(ALL)).then(nodes.number("betrag", 1, Amounts.MAX)));
        }
    }
}
