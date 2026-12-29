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
package de.datenente.cyberente.travel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.messages.Messages;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.Test;

class TravelBlindnessTest {

    private final World world = mock(World.class);
    private final Location here = new Location(this.world, 0, 64, 0);

    private Location away(double blocks) {
        return new Location(this.world, blocks, 64, 0);
    }

    @Test
    void aLongWayByCommandIsTravel() {
        assertTrue(TravelBlindness.isFarTravel(TeleportCause.COMMAND, this.here, away(TravelBlindness.MIN_DISTANCE)));
        assertTrue(TravelBlindness.isFarTravel(TeleportCause.PLUGIN, this.here, away(500)));
    }

    @Test
    void gettingOutAndPearlsAreNot() {
        assertFalse(TravelBlindness.isFarTravel(TeleportCause.PLUGIN, this.here, away(3)));
        assertFalse(TravelBlindness.isFarTravel(TeleportCause.ENDER_PEARL, this.here, away(50)));
    }

    @Test
    void anotherWorldRespectsTheChoiceOfThePlayer() {
        TravelBlindness blindness = new TravelBlindness(mock(Messages.class));
        Location elsewhere = new Location(mock(World.class), 500, 64, 0);
        assertFalse(TravelBlindness.isFarTravel(TeleportCause.PLUGIN, this.here, elsewhere), "has its own event");

        Player player = mock(Player.class);
        PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(player.getPersistentDataContainer()).thenReturn(data);
        when(data.has(any())).thenReturn(true);
        blindness.onChangedWorld(new PlayerChangedWorldEvent(player, this.world));
        verify(player, never()).addPotionEffect(any());
    }
}
