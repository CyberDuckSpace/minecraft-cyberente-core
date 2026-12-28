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
package de.datenente.cyberente.npc;

import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jspecify.annotations.Nullable;

/** Where an NPC stands, as it is written in {@code npcs.json}. */
record NpcPlace(@Nullable String world, double x, double y, double z, float yaw) {

    private static final int CHUNK_BITS = 4;

    static NpcPlace of(Location location) {
        return new NpcPlace(location.getWorld().getName(), location.x(), location.y(), location.z(), location.getYaw());
    }

    /** Empty while its world is not loaded. */
    Optional<Location> location() {
        World loaded = this.world == null ? null : Bukkit.getWorld(this.world);
        return Optional.ofNullable(loaded).map(there -> new Location(there, this.x, this.y, this.z, this.yaw, 0));
    }

    boolean isInChunk(String chunkWorld, int chunkX, int chunkZ) {
        return chunkWorld.equals(this.world)
                && Location.locToBlock(this.x) >> CHUNK_BITS == chunkX
                && Location.locToBlock(this.z) >> CHUNK_BITS == chunkZ;
    }
}
