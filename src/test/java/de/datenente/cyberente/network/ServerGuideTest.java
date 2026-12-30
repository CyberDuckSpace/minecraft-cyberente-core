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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.messages.Messages;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServerGuideTest {

    private final Network network = mock(Network.class);
    private final Player player = mock(Player.class);
    private ServerGuide guide;

    @BeforeEach
    void setUp() {
        Messages messages = mock(Messages.class);
        when(messages.text(anyString(), any(Object[].class)))
                .thenAnswer(call -> Component.text(List.of(call.getArguments()).toString()));
        when(this.network.canSwitch()).thenReturn(true);
        when(this.network.isReady()).thenReturn(true);
        when(this.player.getName()).thenReturn("Anna");
        this.guide = new ServerGuide(this.network, messages);
    }

    private void server(boolean online) {
        ServerAddress address = new ServerAddress("host", 1);
        when(this.network.servers())
                .thenReturn(List.of(
                        new NetworkServer("space", "", Map.of(), address, address, true, online, 3, 20, Map.of())));
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    @Test
    void showsHowManyPlayersAreThere() {
        server(true);
        assertEquals(
                "[network.npc.title, Space]", plain(this.guide.look("space").name()));
        assertEquals("[network.npc.online, 3]", plain(this.guide.look("space").description()));
    }

    @Test
    void invitesOnlyToServersThatRun() {
        server(true);
        assertTrue(plain(this.guide.greeting(this.player, "space").orElseThrow())
                .matches(".*greeting-[123], Space, Anna.*"));
        server(false);
        assertEquals(
                "[network.npc.greeting-offline, Space, Anna]",
                plain(this.guide.greeting(this.player, "space").orElseThrow()));
    }

    @Test
    void staysSilentWhileSwitchingIsOff() {
        server(true);
        when(this.network.canSwitch()).thenReturn(false);
        assertTrue(this.guide.greeting(this.player, "space").isEmpty());
        assertEquals("[network.npc.description]", plain(this.guide.look("space").description()));
    }

    @Test
    void everyServerKeepsItsColor() {
        assertEquals(ServerGuide.color("space"), ServerGuide.color("space"));
        assertNotEquals(ServerGuide.color("space"), ServerGuide.color("cyberente"));
    }
}
