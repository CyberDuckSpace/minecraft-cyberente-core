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
import static org.mockito.Mockito.mock;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.junit.jupiter.api.Test;

class TravelBlindnessTest {

    private final World world = mock(World.class);
    private final Location here = new Location(this.world, 0, 64, 0);

    private Location away(double blocks) {
        return new Location(this.world, blocks, 64, 0);
    }

    @Test
    void anotherWorldOrALongWayIsTravel() {
        Location sameSpot = new Location(mock(World.class), 0, 64, 0);
        assertTrue(TravelBlindness.isTravel(TeleportCause.PLUGIN, this.here, sameSpot));
        assertTrue(TravelBlindness.isTravel(TeleportCause.COMMAND, this.here, away(TravelBlindness.MIN_DISTANCE)));
    }

    @Test
    void gettingOutAndPearlsAreNot() {
        assertFalse(TravelBlindness.isTravel(TeleportCause.PLUGIN, this.here, away(3)));
        assertFalse(TravelBlindness.isTravel(TeleportCause.ENDER_PEARL, this.here, away(50)));
        assertFalse(TravelBlindness.isTravel(
                TeleportCause.NETHER_PORTAL, this.here, new Location(mock(World.class), 0, 64, 0)));
    }
}
