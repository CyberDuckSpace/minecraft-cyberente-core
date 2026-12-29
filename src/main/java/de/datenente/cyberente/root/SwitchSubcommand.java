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
import de.datenente.cyberente.core.CoreFeature;
import de.datenente.cyberente.features.SwitchCommands;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.command.CommandSender;

/** {@code /cyberente enable|disable [feature]}: the switches of the core; without a feature it opens their window. */
public final class SwitchSubcommand implements RootPart {

    /** The one of {@code /cyberente features} in CyberEnte, which declares it. For OPs without that plugin too. */
    public static final String PERMISSION = "cyberente.features";

    private static final String ENABLE = "enable";
    private static final String DISABLE = "disable";

    private final SwitchCommands<CoreFeature> switches;
    private final Messages messages;

    public SwitchSubcommand(SwitchCommands<CoreFeature> switches, Messages messages) {
        this.switches = switches;
        this.messages = messages;
    }

    @Override
    public List<String> names() {
        return List.of(ENABLE, DISABLE);
    }

    @Override
    public List<Entry> entries() {
        return List.of(new Entry(
                "cyberente enable",
                PERMISSION,
                this.messages.raw("command.cyberente.enable.description"),
                this.messages.raw("command.cyberente.enable.usage")));
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        this.switches.execute(sender, args.length == 1 ? List.of() : List.of(args));
    }

    @Override
    public List<LiteralArgumentBuilder<CommandSourceStack>> nodes(Nodes nodes) {
        return Stream.of(ENABLE, DISABLE)
                .map(word -> nodes.choices(nodes.literal(word, PERMISSION), CoreFeature.ids(), null))
                .toList();
    }
}
