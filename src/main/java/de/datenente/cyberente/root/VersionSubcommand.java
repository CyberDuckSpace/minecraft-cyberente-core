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
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

/** {@code version}: the versions of the CyberEnte plugins that run and of the server. */
public final class VersionSubcommand implements RootPart {

    static final String NAME = "version";

    /** In the order they build on each other. */
    static final List<String> PLUGINS = List.of("CyberEnte-Core", "CyberEnte", "CyberEnte-Space");

    private final String root;
    private final String permission;
    private final Function<String, Optional<String>> versions;
    private final String server;
    private final Messages messages;

    /**
     * @param root the command it belongs to, for example {@code space}
     * @param permission of that command
     * @param messages with the texts of the core
     */
    public VersionSubcommand(String root, String permission, Messages messages) {
        this(
                root,
                permission,
                VersionSubcommand::running,
                Bukkit.getName() + " " + Bukkit.getMinecraftVersion(),
                messages);
    }

    /**
     * @param versions the version of a plugin by its name, empty if it does not run
     * @param server name and version of the server
     */
    VersionSubcommand(
            String root,
            String permission,
            Function<String, Optional<String>> versions,
            String server,
            Messages messages) {
        this.root = root;
        this.permission = permission;
        this.versions = versions;
        this.server = server;
        this.messages = messages;
    }

    private static Optional<String> running(String name) {
        return Optional.ofNullable(Bukkit.getPluginManager().getPlugin(name))
                .filter(Plugin::isEnabled)
                .map(plugin -> plugin.getPluginMeta().getVersion());
    }

    @Override
    public List<String> names() {
        return List.of(NAME);
    }

    @Override
    public List<Entry> entries() {
        return List.of(new Entry(
                this.root + " " + NAME,
                this.permission,
                this.messages.raw("command.root.version.description"),
                "/" + this.root + " " + NAME));
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        sender.sendMessage(new ChatList(this.messages).title(this.messages.text("version.header")));
        for (String plugin : PLUGINS) {
            this.versions
                    .apply(plugin)
                    .ifPresent(version -> this.messages.send(sender, "version.line", plugin, version));
        }
        this.messages.send(sender, "version.server", this.server);
    }

    @Override
    public List<LiteralArgumentBuilder<CommandSourceStack>> nodes(Nodes nodes) {
        return List.of(nodes.literal(NAME));
    }
}
