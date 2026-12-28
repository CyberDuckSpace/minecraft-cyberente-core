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
import de.datenente.cyberente.core.CoreConfig;
import de.datenente.cyberente.core.CoreFeature;
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.command.CommandSender;

/**
 * {@code /cyberente enable|disable [feature]}: switches a {@link CoreFeature} for the next start of the server, without a
 * feature it lists them.
 */
public final class SwitchSubcommand implements RootPart {

    /** The one of {@code /cyberente features} in CyberEnte, which declares it. For OPs without that plugin too. */
    static final String PERMISSION = "cyberente.features";

    private static final String ENABLE = "enable";
    private static final String DISABLE = "disable";

    private final CoreConfig config;
    private final Messages messages;

    public SwitchSubcommand(CoreConfig config, Messages messages) {
        this.config = config;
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
        if (args.length == 1) {
            list(sender);
            return;
        }
        String word = args[1];
        Optional<CoreFeature> feature = args.length == 2 ? CoreFeature.byId(word) : Optional.empty();
        if (feature.isEmpty()) {
            this.messages.send(sender, "common.usage", this.messages.raw("command.cyberente.enable.usage"));
            return;
        }
        boolean enable = args[0].toLowerCase(Locale.ROOT).equals(ENABLE);
        this.config.setEnabled(feature.get(), enable);
        this.messages.send(
                sender,
                enable ? "core.feature.enabled" : "core.feature.disabled",
                this.messages.text(feature.get().messageKey()));
    }

    private void list(CommandSender sender) {
        ChatList list = new ChatList(this.messages);
        sender.sendMessage(list.title(this.messages.text("core.feature.header")));
        for (CoreFeature feature : CoreFeature.values()) {
            boolean on = this.config.isEnabled(feature);
            String command = "/cyberente " + (on ? DISABLE : ENABLE) + " " + feature.id();
            sender.sendMessage(list.row(this.messages
                    .text(
                            on ? "core.feature.on" : "core.feature.off",
                            this.messages.text(feature.messageKey()),
                            command)
                    .clickEvent(ClickEvent.runCommand(command))));
        }
    }

    @Override
    public List<LiteralArgumentBuilder<CommandSourceStack>> nodes(Nodes nodes) {
        return Stream.of(ENABLE, DISABLE)
                .map(word -> nodes.choices(nodes.literal(word, PERMISSION), CoreFeature.ids(), null))
                .toList();
    }
}
