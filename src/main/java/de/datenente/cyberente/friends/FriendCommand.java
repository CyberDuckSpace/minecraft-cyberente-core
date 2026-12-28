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
package de.datenente.cyberente.friends;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.settings.PlayerSettings;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /friend}: the menu, and everything in it as subcommand. */
final class FriendCommand extends Command implements TreeCommand {

    private static final String ADD = "add";
    private static final String ACCEPT = "accept";
    private static final String DENY = "deny";
    private static final String CANCEL = "cancel";
    private static final String REMOVE = "remove";
    private static final String LIST = "list";
    private static final String REQUESTS = "requests";
    private static final String JUMP = "jump";
    private static final String TOGGLE = "toggle";
    private static final List<String> WITH_NAME = List.of(ADD, ACCEPT, DENY, CANCEL, REMOVE, JUMP);
    private static final int MAX_PAGE = 1000;

    private final FriendBook book;
    private final FriendControl control;
    private final FriendMenu menu;
    private final FriendView view;
    private final PlayerSettings settings;
    private final Messages messages;

    /** What each subcommand does with the words after it. */
    private final Map<String, BiConsumer<Player, List<String>>> subcommands;

    FriendCommand(
            FriendBook book,
            FriendControl control,
            FriendList list,
            FriendMenu menu,
            FriendView view,
            PlayerSettings settings,
            Messages messages) {
        super(
                "friend",
                messages.raw("command.friend.description"),
                messages.raw("command.friend.usage"),
                List.of("friends"));
        this.setPermission(Friends.PERMISSION);
        this.book = book;
        this.control = control;
        this.menu = menu;
        this.view = view;
        this.settings = settings;
        this.messages = messages;
        this.subcommands = Map.of(
                ADD, withName(control::add),
                ACCEPT, (player, words) -> control.accept(player, first(words)),
                DENY, (player, words) -> control.deny(player, first(words)),
                CANCEL, withName(control::cancel),
                REMOVE, withName(control::remove),
                LIST, withPage(list::showFriends),
                REQUESTS, withPage(list::showRequests),
                JUMP, withName(control::jump),
                TOGGLE, this::toggle);
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return true;
        }
        if (args.length == 0) {
            this.menu.open(player);
            return true;
        }
        String subcommand = args[0].toLowerCase(Locale.ROOT);
        List<String> words = Arrays.asList(args).subList(1, args.length);
        this.subcommands
                .getOrDefault(subcommand, (sentBy, rest) -> usage(sentBy))
                .accept(player, words);
        return true;
    }

    private void usage(Player player) {
        this.messages.send(player, "common.usage", this.getUsage());
    }

    // region Subcommands
    private BiConsumer<Player, List<String>> withName(BiConsumer<Player, String> action) {
        return (player, words) -> {
            if (words.size() == 1) action.accept(player, words.getFirst());
            else usage(player);
        };
    }

    private static String first(List<String> words) {
        return words.isEmpty() ? null : words.getFirst();
    }

    private BiConsumer<Player, List<String>> withPage(BiConsumer<Player, Integer> action) {
        return (player, words) -> {
            if (words.isEmpty()) {
                action.accept(player, 1);
                return;
            }
            try {
                action.accept(player, Integer.parseInt(words.getFirst()));
            } catch (NumberFormatException ex) {
                usage(player);
            }
        };
    }

    private void toggle(Player player, List<String> words) {
        if (words.isEmpty()) {
            this.settings.open(player);
            return;
        }
        FriendSetting.ofWord(words.getFirst())
                .ifPresentOrElse(setting -> this.control.toggle(player, setting), () -> usage(player));
    }
    // endregion

    // region Tree
    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (String name : WITH_NAME) root.then(nodes.literal(name).then(nodes.rest("spieler")));
        for (String name : List.of(LIST, REQUESTS)) {
            root.then(nodes.literal(name).then(nodes.integer("seite", 1, MAX_PAGE)));
        }
        root.then(nodes.choices(nodes.literal(TOGGLE), FriendSetting.words(), null));
    }

    /** Only for names, the rest are fixed words. */
    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args) {
        if (args.length != 2 || !(sender instanceof Player player)) return List.of();
        String typed = args[1].toLowerCase(Locale.ROOT);
        return names(player, args[0].toLowerCase(Locale.ROOT)).stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(typed))
                .toList();
    }

    private List<String> names(Player player, String subcommand) {
        UUID id = player.getUniqueId();
        return switch (subcommand) {
            case ADD -> this.menu.addable(player);
            case ACCEPT, DENY -> names(this.book.requestsTo(id));
            case CANCEL -> names(this.book.requestsOf(id));
            case REMOVE -> names(this.book.friendsOf(id));
            case JUMP ->
                names(this.book.friendsOf(id).stream()
                        .filter(friend -> this.view.serverOf(friend.id()).isPresent())
                        .toList());
            default -> List.of();
        };
    }

    private static List<String> names(List<Person> people) {
        return people.stream().map(Person::name).toList();
    }
    // endregion
}
