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
package de.datenente.cyberente.network;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.npc.ClickNpcs;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /server}, {@code /server tp <name>}, {@code /server list} and {@code /server npc create|remove <name>}. */
final class ServerCommand extends Command implements TreeCommand {

    private static final String TELEPORT = "tp";
    private static final String LIST = "list";
    private static final String NPC = "npc";
    private static final String CREATE = "create";
    private static final String REMOVE = "remove";

    private final Network network;
    private final ClickNpcs npcs;
    private final ServerList list;
    private final Messages messages;

    ServerCommand(Network network, ClickNpcs npcs, ServerList list, Messages messages) {
        super("server", messages.raw("command.server.description"), messages.raw("command.server.usage-tp"), List.of());
        this.setPermission(Network.PERMISSION);
        this.network = network;
        this.npcs = npcs;
        this.list = list;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        String action = args.length >= 1 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (action.equals(LIST) || (action.isEmpty() && !canOpenMenu(sender))) {
            this.list.show(sender);
        } else if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
        } else if (action.isEmpty()) {
            this.network.openMenu(player);
        } else if (action.equals(NPC)) {
            npc(player, args);
        } else if (action.equals(TELEPORT) && args.length == 2) {
            this.network.switchTo(player, args[1].toLowerCase(Locale.ROOT));
        } else {
            this.messages.send(player, "common.usage", this.getUsage());
        }
        return true;
    }

    private boolean canOpenMenu(CommandSender sender) {
        return sender instanceof Player && this.network.canSwitch();
    }

    // region NPC
    private void npc(Player player, String[] args) {
        if (!player.hasPermission(Network.NPC_PERMISSION)) {
            this.messages.send(player, "network.npc.no-permission");
            return;
        }
        String action = args.length == 3 ? args[1].toLowerCase(Locale.ROOT) : "";
        String server = args.length == 3 ? args[2].toLowerCase(Locale.ROOT) : "";
        switch (action) {
            case CREATE -> create(player, server);
            case REMOVE -> {
                boolean removed = this.npcs.remove(player, server);
                this.messages.send(player, removed ? "network.npc.removed" : "network.npc.not-found", server);
            }
            default -> this.messages.send(player, "common.usage", this.messages.raw("command.server.usage-npc"));
        }
    }

    private void create(Player player, String server) {
        if (serverNames().contains(server)) {
            this.npcs.create(player, server);
            this.messages.send(player, "network.npc.created", server);
        } else {
            this.messages.send(player, "network.switch.unknown", server);
        }
    }
    // endregion

    // region Tree
    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.literal(LIST))
                .then(nodes.literal(NPC, Network.NPC_PERMISSION)
                        .then(nodes.literal(CREATE).then(nodes.rest("server")))
                        .then(nodes.literal(REMOVE).then(nodes.rest("server"))))
                .then(nodes.literal(TELEPORT).then(nodes.rest("server")));
    }

    /** Only for the name, the rest are fixed words. */
    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args) {
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return serverNames().stream().filter(name -> name.startsWith(typed)).toList();
    }

    private List<String> serverNames() {
        return this.network.servers().stream().map(NetworkServer::name).toList();
    }
    // endregion
}
