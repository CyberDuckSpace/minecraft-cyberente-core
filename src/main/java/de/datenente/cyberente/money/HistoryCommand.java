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
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.platform.BedrockPlayers;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.time.Instant;
import java.util.List;
import java.util.OptionalInt;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /coins history [spieler] [seite]} */
final class HistoryCommand {

    static final String WORD = "history";

    private static final String COMMAND = "/coins " + WORD + " ";

    private final MoneyHistory history;
    private final MoneySettings settings;
    private final AccountAnswers answers;
    private final PlayerNames names;
    private final HistoryView view;
    private final Messages messages;

    HistoryCommand(
            MoneyHistory history,
            MoneySettings settings,
            AccountAnswers answers,
            PlayerNames names,
            HistoryView view,
            Messages messages) {
        this.history = history;
        this.settings = settings;
        this.answers = answers;
        this.names = names;
        this.view = view;
        this.messages = messages;
    }

    /** @param words what follows {@link #WORD}; a single number is a page, not a player */
    void execute(CommandSender sender, List<String> words) {
        if (words.size() > 2) {
            this.usage(sender);
            return;
        }
        String last = words.isEmpty() ? "1" : words.getLast();
        OptionalInt page = HistoryPage.parse(last);
        if (words.size() == 2 && page.isEmpty()) {
            this.messages.send(sender, "money.history.bad-page", last);
        } else if (words.size() == 2) {
            this.showOther(sender, words.getFirst(), page.getAsInt());
        } else if (page.isPresent()) {
            this.showOwn(sender, page.getAsInt());
        } else {
            this.showOther(sender, last, 1);
        }
    }

    private void usage(CommandSender sender) {
        this.messages.send(sender, "common.usage", this.messages.raw("command.coins.usage-history"));
    }

    /** @param page from 1; one that does not exist becomes the nearest */
    void showOwn(CommandSender sender, int page) {
        if (!(sender instanceof Player player)) {
            this.usage(sender);
            return;
        }
        this.answers.answer(sender, this.history.page(player.getUniqueId(), page), found -> {
            if (found.entries().isEmpty()) {
                this.messages.send(sender, "money.history.empty");
                return;
            }
            Component title = this.messages.text("money.history.title", this.settings.currency());
            this.show(sender, title, found, COMMAND);
        });
    }

    private void showOther(CommandSender sender, String name, int page) {
        if (name.equalsIgnoreCase(sender.getName())) {
            this.showOwn(sender, page);
            return;
        }
        if (!sender.hasPermission(CoinsCommand.OTHERS_PERMISSION)) {
            this.messages.send(sender, "money.own-only");
            return;
        }
        this.answers.find(
                sender,
                name,
                account -> this.answers.answer(sender, this.history.page(account.player(), page), found -> {
                    Component shown = this.names.of(account.player(), account.name());
                    if (found.entries().isEmpty()) {
                        this.messages.send(sender, "money.history.empty-other", shown);
                        return;
                    }
                    Component title = this.messages.text("money.history.title-other", this.settings.currency(), shown);
                    this.show(sender, title, found, COMMAND + account.name() + " ");
                }));
    }

    private void show(CommandSender sender, Component title, HistoryPage page, String command) {
        this.view
                .lines(title, page, number -> command + number, chat(sender), Instant.now())
                .forEach(sender::sendMessage);
    }

    private static HistoryView.Chat chat(CommandSender sender) {
        boolean clicks = sender instanceof Player player && !BedrockPlayers.hasBedrockClient(player);
        return clicks ? HistoryView.Chat.JAVA : HistoryView.Chat.PLAIN;
    }

    /** The way here behind the balance in the chat. */
    Component hint(Player player) {
        return this.messages.text(
                chat(player) == HistoryView.Chat.JAVA ? "money.history.hint" : "money.history.hint.bedrock");
    }

    void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        // Every number: the answer to page 0 is the first page, not an error of Minecraft
        root.then(nodes.literal(WORD)
                .then(nodes.integer("seite", Integer.MIN_VALUE, Integer.MAX_VALUE))
                .then(nodes.player("spieler")
                        .requires(source -> source.getSender().hasPermission(CoinsCommand.OTHERS_PERMISSION))
                        .then(nodes.integer("seite", Integer.MIN_VALUE, Integer.MAX_VALUE))));
    }
}
