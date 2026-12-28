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
package de.datenente.cyberente.party;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Whereabouts;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /party}: the menu, and everything in it as subcommand. */
final class PartyCommand extends Command implements TreeCommand {

    /** After the name of the inviter: joins although something is lost. */
    static final String CONFIRM = "confirm";

    private static final String INVITE = "invite";
    private static final String ACCEPT = "accept";
    private static final String DENY = "deny";
    private static final String LEAVE = "leave";
    private static final String KICK = "kick";
    private static final String PROMOTE = "promote";
    private static final String DEMOTE = "demote";
    private static final String TRANSFER = "transfer";
    private static final String LIST = "list";
    private static final String CHAT = "chat";
    private static final String FOLLOW = "follow";
    private static final String SETTINGS = "settings";
    private static final String ON = "on";
    private static final String OFF = "off";

    private static final List<String> WITH_MEMBER = List.of(KICK, PROMOTE, DEMOTE, TRANSFER);

    private final PartyBook book;
    private final PartyControl control;
    private final PartyMenu menu;
    private final Whereabouts whereabouts;
    private final Messages messages;

    /** What each subcommand does with the words after it. */
    private final Map<String, BiConsumer<Player, List<String>>> subcommands;

    PartyCommand(
            PartyBook book,
            PartyActions actions,
            PartyControl control,
            PartyMenu menu,
            Whereabouts whereabouts,
            Messages messages) {
        super("party", messages.raw("command.party.description"), messages.raw("command.party.usage"), List.of("p"));
        this.setPermission(Parties.PERMISSION);
        this.book = book;
        this.control = control;
        this.menu = menu;
        this.whereabouts = whereabouts;
        this.messages = messages;
        this.subcommands = Map.ofEntries(
                Map.entry(INVITE, withName(control::invite)),
                Map.entry(ACCEPT, this::accept),
                Map.entry(DENY, (player, words) -> control.deny(player, first(words))),
                Map.entry(LEAVE, (player, words) -> control.leave(player)),
                Map.entry(KICK, withName((player, name) -> control.withMember(player, name, actions::kick))),
                Map.entry(PROMOTE, withName((player, name) -> control.withMember(player, name, actions::promote))),
                Map.entry(DEMOTE, withName((player, name) -> control.withMember(player, name, actions::demote))),
                Map.entry(TRANSFER, withName((player, name) -> control.withMember(player, name, actions::transfer))),
                Map.entry(LIST, (player, words) -> control.list(player)),
                Map.entry(CHAT, this::chat),
                Map.entry(FOLLOW, this::follow),
                Map.entry(SETTINGS, this::settings));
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

    private void accept(Player player, List<String> words) {
        boolean confirmed = words.size() == 2 && words.get(1).equalsIgnoreCase(CONFIRM);
        this.control.accept(player, first(words), confirmed, this.menu::confirmJoin);
    }

    private void chat(Player player, List<String> words) {
        if (words.isEmpty()) usage(player);
        else this.control.chat(player, String.join(" ", words));
    }

    private void follow(Player player, List<String> words) {
        if (words.isEmpty()) this.control.toggleFollow(player);
        else isOn(words.getFirst()).ifPresentOrElse(on -> this.control.follow(player, on), () -> usage(player));
    }

    private void settings(Player player, List<String> words) {
        if (words.isEmpty()) {
            if (this.control.isReady(player)) this.menu.openSettings(player);
            return;
        }
        Optional<PartySetting> setting = PartySetting.ofWord(words.getFirst());
        Optional<Boolean> on = words.size() == 2 ? isOn(words.get(1)) : Optional.empty();
        if (setting.isPresent() && on.isPresent()) this.control.set(player, setting.get(), on.get());
        else this.messages.send(player, "common.usage", this.messages.raw("command.party.usage-settings"));
    }

    private static Optional<Boolean> isOn(String word) {
        return switch (word.toLowerCase(Locale.ROOT)) {
            case ON -> Optional.of(true);
            case OFF -> Optional.of(false);
            default -> Optional.empty();
        };
    }
    // endregion

    // region Tree
    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (String name : List.of(INVITE, ACCEPT, DENY)) {
            root.then(nodes.literal(name).then(nodes.rest("spieler")));
        }
        for (String name : WITH_MEMBER) root.then(nodes.literal(name).then(nodes.rest("mitglied")));
        root.then(nodes.literal(LEAVE));
        root.then(nodes.literal(LIST));
        root.then(nodes.literal(CHAT).then(nodes.rest("text")));
        root.then(nodes.choices(nodes.literal(FOLLOW), List.of(ON, OFF), null));
        LiteralArgumentBuilder<CommandSourceStack> settings = nodes.literal(SETTINGS);
        for (PartySetting setting : PartySetting.values()) {
            settings.then(nodes.choices(nodes.literal(setting.word()), List.of(ON, OFF), null));
        }
        root.then(settings);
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

    private Collection<String> names(Player player, String subcommand) {
        Optional<Party> party = this.book.of(player.getUniqueId());
        if (subcommand.equals(INVITE)) {
            return this.whereabouts.names().stream()
                    .filter(name -> !name.equalsIgnoreCase(player.getName()))
                    .filter(name -> party.flatMap(found -> found.member(name)).isEmpty())
                    .toList();
        }
        if (subcommand.equals(ACCEPT) || subcommand.equals(DENY)) {
            return this.book.invitesFor(player.getUniqueId()).stream()
                    .map(invite -> invite.inviter().name())
                    .toList();
        }
        if (!WITH_MEMBER.contains(subcommand)) return List.of();
        return party.stream()
                .flatMap(found -> found.members().stream())
                .filter(member -> !member.id().equals(player.getUniqueId()))
                .map(PartyMember::name)
                .toList();
    }
    // endregion
}
