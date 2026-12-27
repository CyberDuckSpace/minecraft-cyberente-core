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
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** {@code /cyberente give <item> [player] [amount]}: hands out {@link ExtraItems}. */
final class GiveSubcommand implements RootPart {

    static final String NAME = "give";
    static final String PERMISSION = "cyberente.give";

    /** One stack of most items. */
    static final int MAX_AMOUNT = 64;

    private final ExtraItems items;
    private final TaskScheduler scheduler;
    private final Messages messages;

    GiveSubcommand(ExtraItems items, TaskScheduler scheduler, Messages messages) {
        this.items = items;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    @Override
    public List<String> names() {
        return List.of(NAME);
    }

    @Override
    public List<Entry> entries() {
        return List.of(new Entry(
                "cyberente give",
                PERMISSION,
                this.messages.raw("command.cyberente.give.description"),
                this.messages.raw("command.cyberente.give.usage")));
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        Optional<Integer> amount = args.length == 4 ? amount(args[3]) : Optional.of(1);
        if (args.length < 2 || args.length > 4 || amount.isEmpty()) {
            this.messages.send(sender, "give.usage", String.join(", ", this.items.available()));
            return;
        }
        Optional<ItemStack> item = this.items.create(args[1].toLowerCase(Locale.ROOT));
        if (item.isEmpty()) {
            this.messages.send(sender, "give.unknown", String.join(", ", this.items.available()));
            return;
        }
        Player target;
        if (args.length > 2) {
            String name = args[2];
            target = Bukkit.getPlayerExact(name);
            if (target == null) {
                this.messages.send(sender, "common.player-offline", name);
                return;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            this.messages.send(sender, "give.usage", String.join(", ", this.items.available()));
            return;
        }
        List<ItemStack> stacks = ExtraItems.stacks(item.get(), amount.get());
        // Folia: the target may be on another region. What does not fit is dropped
        this.scheduler.runOn(target, () -> target.give(stacks), null);
        this.messages.send(sender, "give.given", amount.get(), item.get().effectiveName(), target.getName());
    }

    static Optional<Integer> amount(String word) {
        try {
            int amount = Integer.parseInt(word);
            return amount >= 1 && amount <= MAX_AMOUNT ? Optional.of(amount) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    @Override
    public List<LiteralArgumentBuilder<CommandSourceStack>> nodes(Nodes nodes) {
        return List.of(nodes.choices(
                nodes.literal(NAME, PERMISSION),
                this.items.ids(),
                nodes.player("spieler").then(nodes.integer("anzahl", 1, MAX_AMOUNT))));
    }
}
