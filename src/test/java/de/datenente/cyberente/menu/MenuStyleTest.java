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
package de.datenente.cyberente.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.Test;

class MenuStyleTest {

    private static Player player(String brand, String saved) {
        Player player = mock(Player.class);
        PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getClientBrandName()).thenReturn(brand);
        when(player.getPersistentDataContainer()).thenReturn(data);
        when(data.get(any(), any())).thenReturn(saved);
        return player;
    }

    @Test
    void findsStylesByName() {
        assertEquals(MenuStyle.CHEST, MenuStyle.byId("Chest").orElseThrow());
        assertEquals(MenuStyle.CHAT, MenuStyle.byId("chat").orElseThrow());
        assertTrue(MenuStyle.byId("window").isEmpty());
    }

    @Test
    void isADialogUntilThePlayerChooses() {
        assertEquals(MenuStyle.DIALOG, MenuStyle.of(player("vanilla", null)));
        assertEquals(MenuStyle.DIALOG, MenuStyle.of(player("vanilla", "from-a-later-version")));
        assertEquals(MenuStyle.CHAT, MenuStyle.of(player("vanilla", "chat")));
        assertEquals(MenuStyle.CHEST, MenuStyle.of(player("vanilla", null), MenuStyle.CHEST));
        assertEquals(MenuStyle.DIALOG, MenuStyle.of(player("Geyser", null), MenuStyle.CHEST));
        assertEquals(MenuStyle.CHAT, MenuStyle.of(player("vanilla", "chat"), MenuStyle.CHEST));
    }

    /** A linked account may have chosen the chat on Java. */
    @Test
    void bedrockHasNoChat() {
        Player bedrock = player("Geyser", "chat");
        assertEquals(MenuStyle.DIALOG, MenuStyle.of(bedrock));
        assertFalse(MenuStyle.CHAT.isPossible(bedrock));
        assertEquals(MenuStyle.CHEST, MenuStyle.of(player("Geyser", "chest")));
    }

    @Test
    void goesThroughAllStyles() {
        Player java = player("vanilla", null);
        assertEquals(MenuStyle.CHEST, MenuStyle.DIALOG.next(java));
        assertEquals(MenuStyle.CHAT, MenuStyle.CHEST.next(java));
        assertEquals(MenuStyle.DIALOG, MenuStyle.CHAT.next(java));
        assertEquals(MenuStyle.DIALOG, MenuStyle.CHEST.next(player("Geyser", null)));
    }
}
