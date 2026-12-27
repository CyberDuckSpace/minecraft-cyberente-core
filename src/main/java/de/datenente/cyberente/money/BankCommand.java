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
import de.datenente.cyberente.npc.ClickNpcs;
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

/** {@code /bank}, {@code /bank deposit|withdraw <betrag|all>} and {@code /bank npc create|remove}. */
final class BankCommand extends Command implements TreeCommand {

    static final String NPC_PERMISSION = "cyberente.bank.npc";

    private static final String ALL = "all";
    private static final String NPC = "npc";
    private static final String CREATE = "create";
    private static final String REMOVE = "remove";
    /** All bank NPCs do the same. */
    private static final String NPC_JOB = "bank";

    private final BankMenu bank;
    private final ClickNpcs npcs;
    private final Messages messages;

    BankCommand(BankMenu bank, ClickNpcs npcs, Messages messages) {
        super("bank", messages.raw("command.bank.description"), messages.raw("command.bank.usage"), List.of());
        this.setPermission(BankMenu.PERMISSION);
        this.bank = bank;
        this.npcs = npcs;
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
        } else if (args.length == 2 && args[0].equalsIgnoreCase(NPC)) {
            this.npc(player, args[1]);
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
            if (error == null) player.sendMessage(text);
            else this.messages.send(player, "common.database-unavailable");
        });
    }

    private static String word(BankMenu.Move move) {
        return move.name().toLowerCase(Locale.ROOT);
    }
    // endregion

    private void npc(Player player, String action) {
        if (!player.hasPermission(NPC_PERMISSION)) {
            this.messages.send(player, "bank.npc.no-permission");
        } else if (action.equalsIgnoreCase(CREATE)) {
            this.npcs.create(
                    player, NPC_JOB, this.messages.text("bank.npc.name"), this.messages.text("bank.npc.description"));
            this.messages.send(player, "bank.npc.created");
        } else if (action.equalsIgnoreCase(REMOVE)) {
            boolean removed = this.npcs.remove(player, NPC_JOB);
            this.messages.send(player, removed ? "bank.npc.removed" : "bank.npc.not-found");
        } else {
            this.messages.send(player, "common.usage", this.messages.raw("command.bank.usage-npc"));
        }
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (BankMenu.Move move : BankMenu.Move.values()) {
            root.then(nodes.literal(word(move)).then(nodes.literal(ALL)).then(nodes.number("betrag", 1, Amounts.MAX)));
        }
        root.then(nodes.literal(NPC, NPC_PERMISSION).then(nodes.literal(CREATE)).then(nodes.literal(REMOVE)));
    }
}
