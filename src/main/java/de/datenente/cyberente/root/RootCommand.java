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
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.menu.TextPage;
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.updater.UpdaterModule;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.Getter;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * {@code /cyberente}: the core brings {@code update}, {@code restart}, {@code give} and {@code version}, so they are there before the other plugins are
 * installed. Those add their parts, CyberEnte the help.
 */
public final class RootCommand extends Command implements TreeCommand {

    public static final String PERMISSION = "cyberente.help";

    private final Messages messages;
    private final List<RootPart> parts = new CopyOnWriteArrayList<>();
    /** {@code /update}. */
    @Getter
    private final Command updateCommand;

    /** {@code /item}, which extends that of Minecraft. */
    @Getter
    private final List<Command> itemCommands;

    /** Answers without a subcommand; until a plugin brings one the core lists the parts. */
    private volatile @Nullable RootPart start;

    public RootCommand(
            UpdaterModule updater,
            ServerRestart restart,
            TextPage page,
            BedrockPlayers bedrockPlayers,
            ExtraItems items,
            TaskScheduler scheduler,
            Messages messages) {
        super(
                "cyberente",
                messages.raw("command.cyberente.description"),
                messages.raw("command.cyberente.usage"),
                List.of("ce"));
        this.setPermission(PERMISSION);
        this.messages = messages;
        RootPart update = new UpdateSubcommand(updater, messages, page, bedrockPlayers);
        this.parts.add(update);
        this.parts.add(new RestartSubcommand(restart, messages));
        this.updateCommand = new ShortCommand(update, update.entries().getFirst());
        GiveSubcommand give = new GiveSubcommand(items, scheduler, messages);
        this.parts.add(give);
        this.itemCommands = List.of(new ItemCommand(give, messages), new GiveCommand(give, messages));
        this.parts.add(new VersionSubcommand(
                VersionSubcommand::running, Bukkit.getName() + " " + Bukkit.getMinecraftVersion(), messages));
    }

    /** Only in the {@code onEnable} of a plugin: the command tree is built afterwards. */
    public void add(RootPart part) {
        this.parts.add(part);
    }

    /** Like {@link #add}, for the part that also answers {@code /cyberente} alone. */
    public void addStart(RootPart part) {
        this.parts.addFirst(part);
        this.start = part;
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
        else this.messages.send(sender, "common.usage", this.getUsage());
        return true;
    }

    private Optional<RootPart> find(String word) {
        String name = word.toLowerCase(Locale.ROOT);
        return this.parts.stream().filter(part -> part.names().contains(name)).findFirst();
    }

    private void list(CommandSender sender) {
        ChatList list = new ChatList(this.messages);
        sender.sendMessage(list.title(this.messages.text("root.header")));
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
