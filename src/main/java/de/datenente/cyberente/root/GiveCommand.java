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
package de.datenente.cyberente.root;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /give <targets> cyberente:<id> [variant] [amount]} in addition to the items of Minecraft. Register it with
 * {@code BrigadierCommands#extend}, otherwise those would be gone.
 */
public final class GiveCommand extends Command implements TreeCommand {

    /** The name Minecraft gives this argument: only then Brigadier merges the two. */
    static final String TARGETS = "targets";

    private final GiveSubcommand give;
    private final Messages messages;

    public GiveCommand(GiveSubcommand give, Messages messages) {
        super(
                "give",
                messages.raw("command.cyberente.give.description"),
                messages.raw("command.give.usage"),
                List.of());
        this.setPermission(GiveSubcommand.PERMISSION);
        this.give = give;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length < 2) {
            this.messages.send(sender, "common.usage", this.getUsage());
            return true;
        }
        List<Player> targets = targets(sender, args[0]);
        if (targets.isEmpty()) {
            this.messages.send(sender, "common.player-offline", args[0]);
            return true;
        }
        this.give.give(sender, targets, Arrays.asList(args).subList(1, args.length));
        return true;
    }

    /** A name or a selector like {@code @a}. */
    private static List<Player> targets(CommandSender sender, String word) {
        try {
            List<Entity> selected = Bukkit.selectEntities(sender, word);
            return selected.stream()
                    .filter(Player.class::isInstance)
                    .map(Player.class::cast)
                    .toList();
        } catch (IllegalArgumentException malformed) {
            return List.of();
        }
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.acceptOwnIds(this.give.addItems(
                nodes.players(TARGETS),
                nodes,
                GiveSubcommand.NAMESPACE,
                GiveSubcommand.amount(nodes).build())));
    }
}
