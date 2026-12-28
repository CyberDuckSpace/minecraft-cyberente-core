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

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /cyberente give <item> [variant] [player] [amount]}: hands out {@link ExtraItems}. Also
 * {@link ItemCommand} and {@link GiveCommand}.
 */
final class GiveSubcommand implements RootPart {

    static final String NAME = "give";
    static final String PERMISSION = ExtraItems.PERMISSION;
    static final String NAMESPACE = "cyberente:";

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

    /** None: the list of commands has {@link GiveCommand} and {@link ItemCommand}. */
    @Override
    public List<Entry> entries() {
        return List.of();
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        Map<String, String> chosen =
                args.length < 2 ? Map.of() : chosen(Arrays.asList(args).subList(1, args.length));
        // Where the player would be
        int next = 2 + chosen.size();
        if (args.length < 2 || args.length > next + 2) {
            this.messages.send(sender, "item.usage", names(", "));
            return;
        }
        Player target;
        if (args.length > next) {
            String name = args[next];
            target = Bukkit.getPlayerExact(name);
            if (target == null) {
                this.messages.send(sender, "common.player-offline", name);
                return;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            this.messages.send(sender, "item.usage", names(", "));
            return;
        }
        String amount = args.length == next + 2 ? args[next + 1] : "1";
        if (handOut(sender, List.of(target), args[1], chosen, amount)) return;
        hand(sender, List.of(target), find(args[1], chosen), amount);
    }

    /** The words behind the first one, our item, that choose its variant, by the name of the choice. */
    private Map<String, String> chosen(List<String> words) {
        Map<String, String> chosen = new HashMap<>();
        for (ExtraItems.Choice choice : this.items.choices(id(words.getFirst()))) {
            int next = 1 + chosen.size();
            if (next >= words.size()) break;
            String word = words.get(next).toLowerCase(Locale.ROOT);
            if (choice.accepts(word)) chosen.put(choice.name(), word);
        }
        return chosen;
    }

    /** @param words the item, its variant and the amount; only the item is needed */
    void give(CommandSender sender, List<Player> targets, List<String> words) {
        Map<String, String> chosen = chosen(words);
        int next = 1 + chosen.size();
        if (words.size() > next + 1) {
            this.messages.send(sender, "give.usage", names(", "));
            return;
        }
        String amount = words.size() > next ? words.get(next) : "1";
        if (handOut(sender, targets, words.getFirst(), chosen, amount)) return;
        hand(sender, targets, find(words.getFirst(), chosen), amount);
    }

    /** @return false if it is an item like any other */
    private boolean handOut(
            CommandSender sender, List<Player> targets, String word, Map<String, String> chosen, String amountWord) {
        ExtraItems.HandOut handOut = this.items.handOut(id(word)).orElse(null);
        if (handOut == null) return false;
        amount(amountWord)
                .ifPresentOrElse(
                        amount -> targets.forEach(target -> handOut.give(sender, target, chosen, amount)),
                        () -> this.messages.send(sender, "give.amount", MAX_AMOUNT));
        return true;
    }

    /** Checks item and amount and tells the sender what came of it. */
    private void hand(CommandSender sender, List<Player> targets, Optional<ItemStack> item, String amountWord) {
        Optional<Integer> amount = amount(amountWord);
        if (amount.isEmpty()) {
            this.messages.send(sender, "give.amount", MAX_AMOUNT);
            return;
        }
        if (item.isEmpty()) {
            this.messages.send(sender, "give.unknown", names(", "));
            return;
        }
        for (Player target : targets) {
            List<ItemStack> stacks = ExtraItems.stacks(item.get(), amount.get());
            // Folia: the target may be on another region. What does not fit is dropped
            this.scheduler.runOn(target, () -> target.give(stacks), null);
        }
        tell(sender, targets, amount.get(), item.get().effectiveName());
    }

    /** One line for each: the sender reads who got it, the others what they got. */
    private void tell(CommandSender sender, List<Player> targets, int amount, Component item) {
        for (Player target : targets) {
            if (!target.equals(sender)) this.messages.send(target, "give.received", amount, item);
        }
        if (targets.size() > 1) {
            this.messages.send(sender, "give.given-many", amount, item, targets.size());
        } else if (targets.contains(sender)) {
            this.messages.send(sender, "give.received", amount, item);
        } else if (!targets.isEmpty()) {
            this.messages.send(
                    sender, "give.given", amount, item, targets.getFirst().getName());
        }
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
        return List.of(addItems(
                nodes.literal(NAME, PERMISSION), nodes, "", receiver(nodes).build()));
    }

    /** All of our items with their variants below {@code parent}, and {@code last} behind each. */
    <T extends ArgumentBuilder<CommandSourceStack, T>> T addItems(
            T parent, Nodes nodes, String namespace, CommandNode<CommandSourceStack> last) {
        for (String id : this.items.ids()) {
            parent.then(addChoices(nodes.literal(namespace + id), nodes, this.items.choices(id), last));
        }
        return parent;
    }

    /** The next thing to choose, one after that, or {@code last}. */
    static LiteralArgumentBuilder<CommandSourceStack> addChoices(
            LiteralArgumentBuilder<CommandSourceStack> parent,
            Nodes nodes,
            List<ExtraItems.Choice> choices,
            CommandNode<CommandSourceStack> last) {
        // From the last choice to the first; the nodes are shared, or their number would multiply. By name, because
        // Brigadier merges nodes of the same name, and shared ones would become their own children
        Map<String, CommandNode<CommandSourceStack>> next = new LinkedHashMap<>(Map.of(last.getName(), last));
        for (ExtraItems.Choice choice : choices.reversed()) {
            Map<String, CommandNode<CommandSourceStack>> longer = new LinkedHashMap<>(next);
            if (choice.isNumber()) {
                longer.put(choice.name(), with(nodes.integer(choice.name(), choice.min(), choice.max()), next));
            }
            // A word of two choices belongs to the first one, as in chosen()
            for (String word : choice.words()) longer.put(word, with(nodes.literal(word), next));
            next = longer;
        }
        next.values().forEach(parent::then);
        return parent;
    }

    private static CommandNode<CommandSourceStack> with(
            ArgumentBuilder<CommandSourceStack, ?> word, Map<String, CommandNode<CommandSourceStack>> next) {
        next.values().forEach(word::then);
        return word.build();
    }

    /** Who gets how many. */
    static RequiredArgumentBuilder<CommandSourceStack, ?> receiver(Nodes nodes) {
        return nodes.player("spieler").then(amount(nodes));
    }

    static RequiredArgumentBuilder<CommandSourceStack, ?> amount(Nodes nodes) {
        return nodes.integer("anzahl", 1, MAX_AMOUNT);
    }

    /** Those that can be given now. */
    String names(String separator) {
        return this.items.available().stream().map(id -> NAMESPACE + id).collect(Collectors.joining(separator));
    }

    /** One of ours or an item of Minecraft, both like in {@code /give}. */
    private Optional<ItemStack> find(String word, Map<String, String> chosen) {
        Optional<ItemStack> ours = this.items.create(id(word), chosen);
        return ours.isPresent() ? ours : ofMinecraft(word);
    }

    private static Optional<ItemStack> ofMinecraft(String word) {
        try {
            return Optional.of(Bukkit.getItemFactory().createItemStack(word)).filter(item -> !item.isEmpty());
        } catch (IllegalArgumentException unknown) {
            return Optional.empty();
        }
    }

    private static String id(String word) {
        String id = word.toLowerCase(Locale.ROOT);
        return id.startsWith(NAMESPACE) ? id.substring(NAMESPACE.length()) : id;
    }
}
