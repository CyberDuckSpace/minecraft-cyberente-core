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
import de.datenente.cyberente.features.SwitchCommands;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.List;
import org.bukkit.command.CommandSender;

/** {@code features [enable|disable <feature>]}: the switches of a plugin; without words the window of all plugins opens. */
public final class FeaturesSubcommand implements RootPart {

    static final String NAME = "features";

    private final SwitchCommands<?> switches;
    private final Messages messages;

    /** @param messages with the texts of the core */
    public FeaturesSubcommand(SwitchCommands<?> switches, Messages messages) {
        this.switches = switches;
        this.messages = messages;
    }

    @Override
    public List<String> names() {
        return List.of(NAME);
    }

    @Override
    public List<Entry> entries() {
        return List.of(new Entry(
                this.switches.command().substring(1),
                this.switches.permission(),
                this.messages.raw("command.root.features.description"),
                this.switches.usage()));
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(this.switches.permission())) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        this.switches.execute(sender, Arrays.asList(args).subList(1, args.length));
    }

    @Override
    public List<LiteralArgumentBuilder<CommandSourceStack>> nodes(Nodes nodes) {
        LiteralArgumentBuilder<CommandSourceStack> node = nodes.literal(NAME, this.switches.permission());
        this.switches.arguments(node, nodes);
        return List.of(node);
    }
}
