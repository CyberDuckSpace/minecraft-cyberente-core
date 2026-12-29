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
package de.datenente.cyberente.features;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * The part of a command for the {@link Switches} of a plugin: nothing opens the window (the console gets a list),
 * {@code enable <feature>} and {@code disable <feature>} change one. The same for all plugins; the command itself checks
 * the permission. From {@link SwitchBoard#add}.
 */
public final class SwitchCommands<S extends Enum<S> & Switch<S>> {

    private static final String ENABLE = "enable";
    private static final String DISABLE = "disable";

    private final SwitchBoard board;
    private final SwitchList<S> list;
    private final TaskScheduler scheduler;
    private final Messages messages;

    SwitchCommands(SwitchBoard board, SwitchList<S> list, TaskScheduler scheduler, Messages messages) {
        this.board = board;
        this.list = list;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** What comes before {@code enable} and {@code disable}, with the slash. */
    public String command() {
        return this.list.command();
    }

    /** Who may use it; the command around it checks that. */
    public String permission() {
        return this.list.permission();
    }

    public String usage() {
        return this.list.command() + " [enable|disable <funktion>]";
    }

    /** @param words what was typed after the command */
    public void execute(CommandSender sender, List<String> words) {
        if (words.isEmpty()) {
            if (sender instanceof Player player) this.board.open(player, this.list);
            else print(sender);
            return;
        }
        String action = words.getFirst().toLowerCase(Locale.ROOT);
        if (words.size() != 2 || !action.equals(ENABLE) && !action.equals(DISABLE)) {
            this.messages.send(sender, "common.usage", usage());
            return;
        }
        String name = words.getLast();
        Optional<S> feature = this.list.switches().find(name);
        if (feature.isEmpty()) {
            this.messages.send(sender, "features.unknown", name);
            return;
        }
        this.scheduler.runGlobal(() -> change(sender, feature.get(), action.equals(ENABLE)));
    }

    private void change(CommandSender sender, S feature, boolean on) {
        boolean changed = this.board.set(sender, this.list, feature, on);
        Component news = this.list.news(feature);
        sender.sendMessage(changed ? news : this.messages.text("features.already", news));
    }

    /** For the console, which has no window. */
    private void print(CommandSender sender) {
        ChatList look = new ChatList(this.messages);
        sender.sendMessage(look.title(
                this.messages.text("features.heading", this.list.plugin().name())));
        for (SwitchList.Group<S> group : this.list.groups()) {
            for (S feature : group.features()) {
                sender.sendMessage(
                        this.messages.text("features.line", this.list.label(feature), this.list.hint(feature)));
            }
        }
        List<String> others = this.board.others(sender, this.list);
        if (!others.isEmpty()) this.messages.send(sender, "features.more", String.join(", ", others));
    }

    public void arguments(ArgumentBuilder<CommandSourceStack, ?> parent, Nodes nodes) {
        for (String action : List.of(ENABLE, DISABLE)) {
            parent.then(
                    nodes.choices(nodes.literal(action), this.list.switches().words(), null));
        }
    }
}
