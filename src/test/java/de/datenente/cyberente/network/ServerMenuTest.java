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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuAnswers;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ServerMenuTest {

    private final Network network = mock(Network.class);
    private final Menus menus = mock(Menus.class);
    private final Player player = mock(Player.class);
    private final Messages messages = Messages.bundled(Logger.getLogger(ServerMenuTest.class.getName()));
    private final ServerMenu menu = new ServerMenu(
            this.network,
            this.menus,
            new PlayerNames(this.messages, id -> false, id -> Optional.empty()),
            this.messages);

    @BeforeEach
    void setUp() {
        when(this.network.isReady()).thenReturn(true);
        when(this.network.serverName()).thenReturn("cyberente");
        when(this.player.hasPermission(Network.PERMISSION)).thenReturn(true);
        when(this.player.getUniqueId()).thenReturn(UUID.randomUUID());
        List<NetworkServer> servers = List.of(server("cyberente", 1), server("space", 6));
        when(this.network.servers()).thenReturn(servers);
    }

    private static NetworkServer server(String name, int players) {
        ServerAddress address = new ServerAddress("host", 1);
        Map<UUID, String> names = new LinkedHashMap<>();
        for (int i = players; i > 0; i--) names.put(new UUID(0, i), "P" + i);
        return new NetworkServer(name, "", Map.of(), address, address, true, true, players, 20, names);
    }

    private Menu shown() {
        ArgumentCaptor<Menu> menu = ArgumentCaptor.forClass(Menu.class);
        verify(this.menus, atLeastOnce()).show(eq(this.player), menu.capture());
        return menu.getValue();
    }

    private void click(int button) {
        this.shown().buttons().get(button).onClick().accept(this.player, MenuAnswers.NONE);
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    @Test
    void theListHasEveryServerWithItsPlayers() {
        this.menu.openList(this.player);
        List<MenuEntry> buttons = this.shown().buttons();
        assertEquals("CyberEnte (1/20)", plain(buttons.get(0).label()));
        assertTrue(buttons.get(0).chosen() && !buttons.get(1).chosen(), "not where the player is");
        assertEquals("Dort: P1, P2, P3, P4, P5, P6", plain(buttons.get(1).hint()));
    }

    @Test
    void bedrockGetsAShortHint() {
        when(this.player.getClientBrandName()).thenReturn("Geyser");
        this.menu.openList(this.player);
        assertEquals(
                "Dort: P1, P2, P3, P4 und 2 weitere",
                plain(this.shown().buttons().get(1).hint()));
    }

    @Test
    void anOldMenuDoesNotSwitchWithoutThePermission() {
        this.menu.openList(this.player);
        when(this.player.hasPermission(Network.PERMISSION)).thenReturn(false);
        this.click(1);
        verify(this.network, never()).switchTo(any(), any());
        when(this.player.hasPermission(Network.PERMISSION)).thenReturn(true);
        this.click(1);
        verify(this.network).switchTo(this.player, "space");
    }
}
