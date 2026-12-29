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
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * The main command of a plugin: {@code /core}, {@code /cyberente} and {@code /space}. All have {@link FeaturesSubcommand} and
 * {@link VersionSubcommand}, a plugin adds its own parts. Without a subcommand it lists them.
 */
public final class RootCommand extends Command implements TreeCommand {

    private final Component title;
    private final Messages messages;
    private final List<RootPart> parts = new CopyOnWriteArrayList<>();

    /** Answers without a subcommand, if the plugin has something better than the list. */
    private volatile @Nullable RootPart start;

    /**
     * @param title name of the plugin, above the list
     * @param messages with the texts of the core
     */
    public RootCommand(
            String name,
            List<String> aliases,
            String permission,
            String description,
            Component title,
            Messages messages) {
        super(name, description, "/" + name, aliases);
        this.setPermission(permission);
        this.title = title;
        this.messages = messages;
    }

    /** Only in {@code onEnable}: the command tree is built afterwards. */
    public RootCommand add(RootPart part) {
        this.parts.add(part);
        return this;
    }

    /** Adds the part that also answers without a subcommand. */
    public RootCommand addStart(RootPart part) {
        this.start = part;
        return add(part);
    }

    /** For the list of commands. */
    public List<RootPart.Entry> entries() {
        return this.parts.stream().flatMap(part -> part.entries().stream()).toList();
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length == 0) {
            RootPart first = this.start;
            if (first == null) list(sender);
            else first.execute(sender, new String[] {first.names().getFirst()});
            return true;
        }
        Optional<RootPart> part = find(args[0]);
        if (part.isPresent()) part.get().execute(sender, args);
        else this.messages.send(sender, "common.usage", usage());
        return true;
    }

    private Optional<RootPart> find(String word) {
        String name = word.toLowerCase(Locale.ROOT);
        return this.parts.stream().filter(part -> part.names().contains(name)).findFirst();
    }

    private String usage() {
        return "/" + this.getName() + " "
                + this.parts.stream().map(part -> part.names().getFirst()).collect(Collectors.joining("|"));
    }

    private void list(CommandSender sender) {
        ChatList list = new ChatList(this.messages);
        sender.sendMessage(list.title(this.messages.text("root.title", this.title)));
        for (RootPart.Entry entry : entries()) {
            if (sender.hasPermission(entry.permission())) {
                sender.sendMessage(list.row(this.messages.text("root.command", entry.name(), entry.description()))
                        .hoverEvent(HoverEvent.showText(this.messages.text("menu.chat.hover")))
                        .clickEvent(ClickEvent.suggestCommand("/" + entry.name() + " ")));
            }
        }
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (RootPart part : this.parts) part.nodes(nodes).forEach(root::then);
    }
}
