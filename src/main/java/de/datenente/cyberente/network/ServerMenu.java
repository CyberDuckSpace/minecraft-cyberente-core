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

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.platform.BedrockPlayers;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The servers as buttons: the others to switch, or all of them with their players. */
final class ServerMenu {

    /** More names do not fit into a hint. */
    private static final int MAX_NAMES = 20;

    /** A form of Bedrock only has a hint if it is short. */
    private static final int MAX_BEDROCK_NAMES = 4;

    private final Network network;
    private final Menus menus;
    private final PlayerNames names;
    private final Messages messages;

    ServerMenu(Network network, Menus menus, PlayerNames names, Messages messages) {
        this.network = network;
        this.menus = menus;
        this.names = names;
        this.messages = messages;
    }

    void open(Player player) {
        if (!this.network.canSwitch()) {
            this.messages.send(player, "network.switch.disabled");
            return;
        }
        if (!this.network.isReady()) {
            this.messages.send(player, "network.unavailable");
            return;
        }
        List<MenuEntry> buttons = this.network.servers().stream()
                .filter(server -> !server.name().equals(this.network.serverName()))
                .map(this::button)
                .toList();
        if (buttons.isEmpty()) {
            this.messages.send(player, "network.menu.empty");
            return;
        }
        this.menus.show(
                player,
                Menu.list(this.messages.text("network.menu.title"))
                        .buttons(buttons)
                        .build());
    }

    private MenuEntry button(NetworkServer server) {
        String key = server.online() ? "network.menu.online" : "network.menu.offline";
        Component label =
                this.messages.text(key, ServerNames.shown(server.name()), server.onlinePlayers(), server.maxPlayers());
        return MenuEntry.of(
                label,
                server.online() ? Material.LIME_DYE : Material.GRAY_DYE,
                clicker -> this.switchTo(clicker, server));
    }

    /** {@code /server list}: this server, too, and who plays where. */
    void openList(Player player) {
        if (!this.network.isReady()) {
            this.messages.send(player, "network.unavailable");
            return;
        }
        int maxNames = BedrockPlayers.hasBedrockClient(player) ? MAX_BEDROCK_NAMES : MAX_NAMES;
        Menu.Builder menu = Menu.list(this.messages.text("network.list.title")).searchable();
        for (NetworkServer server : this.network.servers()) menu.button(this.listed(server, maxNames));
        this.menus.show(player, menu.build());
    }

    private MenuEntry listed(NetworkServer server, int maxNames) {
        boolean here = server.name().equals(this.network.serverName());
        MenuEntry button = this.button(server).withChosen(here);
        if (server.players().isEmpty()) return button;
        Component names = ServerList.names(this.names, server, maxNames);
        int more = server.players().size() - maxNames;
        return button.withHint(
                more > 0
                        ? this.messages.text("network.list.hint-more", names, more)
                        : this.messages.text("network.list.hint", names));
    }

    /** The menu may be older than the rights of the player. */
    private void switchTo(Player player, NetworkServer server) {
        if (player.hasPermission(Network.PERMISSION)) this.network.switchTo(player, server.name());
        else this.messages.send(player, "common.no-permission");
    }
}
