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
package de.datenente.cyberente.whitelist;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.root.RootPart;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /cyberente whitelist}: {@code /whitelist} stays that of Minecraft. */
final class WhitelistCommand implements RootPart {

    static final String PERMISSION = "cyberente.whitelist";

    private static final String NAME = "whitelist";
    private static final String ADD = "add";
    private static final String REMOVE = "remove";
    private static final String LIST = "list";
    private static final String ON = "on";
    private static final String OFF = "off";

    private final Whitelist whitelist;
    private final WhitelistWatch watch;
    private final PlayerSearch search;
    private final WhitelistView view;
    private final Predicate<UUID> operators;
    private final BedrockPlayers bedrockPlayers;
    private final Messages messages;

    WhitelistCommand(
            Whitelist whitelist,
            WhitelistWatch watch,
            PlayerSearch search,
            WhitelistView view,
            Predicate<UUID> operators,
            BedrockPlayers bedrockPlayers,
            Messages messages) {
        this.whitelist = whitelist;
        this.watch = watch;
        this.search = search;
        this.view = view;
        this.operators = operators;
        this.bedrockPlayers = bedrockPlayers;
        this.messages = messages;
    }

    @Override
    public List<String> names() {
        return List.of(NAME);
    }

    @Override
    public List<Entry> entries() {
        return List.of(new Entry(
                "cyberente " + NAME,
                PERMISSION,
                this.messages.raw("command.cyberente.whitelist.description"),
                this.messages.raw("command.cyberente.whitelist.usage")));
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        String action = args.length == 1 ? LIST : args[1].toLowerCase(Locale.ROOT);
        // Names of Bedrock can have spaces
        String rest = args.length < 3
                ? ""
                : String.join(" ", Arrays.copyOfRange(args, 2, args.length)).trim();
        switch (action) {
            case ADD -> withName(sender, rest, this::add);
            case REMOVE -> withName(sender, rest, this::remove);
            case LIST -> list(sender, rest);
            case ON -> switchOn(sender);
            case OFF -> switchOff(sender);
            default -> usage(sender);
        }
    }

    private void usage(CommandSender sender) {
        this.messages.send(sender, "common.usage", this.messages.raw("command.cyberente.whitelist.usage"));
    }

    // region Players
    @FunctionalInterface
    private interface NameAction {
        void run(CommandSender sender, String name);
    }

    private void withName(CommandSender sender, String name, NameAction action) {
        if (name.isEmpty()) usage(sender);
        else action.run(sender, name);
    }

    private void add(CommandSender sender, String name) {
        answer(
                sender,
                this.search.find(name),
                found -> found.ifPresentOrElse(
                        player -> add(sender, player),
                        () -> this.messages.send(
                                sender,
                                AccountSearch.isJavaName(name) ? "whitelist.unknown.java" : "whitelist.unknown.bedrock",
                                name)));
    }

    private void add(CommandSender sender, Person player) {
        String edition = this.bedrockPlayers.isBedrock(player.id()) ? "Bedrock" : "Java";
        answer(sender, this.whitelist.add(player, Editor.of(sender)), added -> {
            this.messages.send(sender, added ? "whitelist.added" : "whitelist.already", player.name(), edition);
            this.watch.check();
        });
    }

    private void remove(CommandSender sender, String name) {
        answer(sender, this.whitelist.remove(name, Editor.of(sender)), removed -> {
            if (removed.isEmpty()) {
                this.messages.send(sender, "whitelist.not-listed", name);
                return;
            }
            for (Person player : removed) {
                boolean stays = this.operators.test(player.id());
                this.messages.send(sender, stays ? "whitelist.removed.op" : "whitelist.removed", player.name());
            }
            this.watch.check();
        });
    }

    private void list(CommandSender sender, String page) {
        int number;
        try {
            number = page.isEmpty() ? 1 : Integer.parseInt(page);
        } catch (NumberFormatException ex) {
            usage(sender);
            return;
        }
        boolean clicks = sender instanceof Player player && !BedrockPlayers.hasBedrockClient(player);
        answer(
                sender,
                this.whitelist.page(number),
                found -> this.view.lines(found, clicks).forEach(sender::sendMessage));
    }
    // endregion

    // region Switch
    private void switchOn(CommandSender sender) {
        answer(sender, this.whitelist.setEnabled(true, Editor.of(sender)), imported -> {
            this.watch.check();
            answer(sender, this.whitelist.snapshot(), now -> tellOn(sender, imported, now));
        });
    }

    private void tellOn(CommandSender sender, int imported, Snapshot now) {
        this.messages.send(sender, "whitelist.on", now.players().size());
        if (imported > 0) this.messages.send(sender, "whitelist.on.imported", imported);
        String guests = Bukkit.getOnlinePlayers().stream()
                .filter(player -> !now.lists(player.getUniqueId()) && !this.operators.test(player.getUniqueId()))
                .map(Player::getName)
                .collect(Collectors.joining(", "));
        if (!guests.isEmpty()) this.messages.send(sender, "whitelist.on.guests", guests);
        if (Bukkit.hasWhitelist()) this.messages.send(sender, "whitelist.on.minecraft");
    }

    private void switchOff(CommandSender sender) {
        answer(sender, this.whitelist.setEnabled(false, Editor.of(sender)), done -> {
            this.watch.check();
            this.messages.send(sender, "whitelist.off");
        });
    }
    // endregion

    private <T> void answer(CommandSender sender, CompletableFuture<T> result, Consumer<T> then) {
        result.whenComplete((value, error) -> {
            if (error == null) then.accept(value);
            else this.messages.send(sender, "common.database-unavailable");
        });
    }

    @Override
    public List<LiteralArgumentBuilder<CommandSourceStack>> nodes(Nodes nodes) {
        LiteralArgumentBuilder<CommandSourceStack> node = nodes.literal(NAME, PERMISSION);
        node.then(nodes.literal(ADD).then(nodes.text("spieler", (sender, words) -> notListed())));
        node.then(nodes.literal(REMOVE).then(nodes.text("spieler", (sender, words) -> this.watch.names())));
        node.then(nodes.literal(LIST).then(nodes.integer("seite", 1, Integer.MAX_VALUE)));
        node.then(nodes.literal(ON));
        node.then(nodes.literal(OFF));
        return List.of(node);
    }

    private List<String> notListed() {
        List<String> listed = this.watch.names();
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> !listed.contains(name))
                .toList();
    }
}
