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

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Mannequin;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/** The entity of an NPC and the place where it belongs. */
final class NpcFigure {

    /** x, y and z where it was placed; fixed like the marks of the kinds. */
    private static final NamespacedKey PLACE_KEY = new NamespacedKey("cyberente", "network_npc_place");

    /** Where it looks when nobody is there. NPCs from before 3.1.4 get it when they are loaded. */
    private static final NamespacedKey YAW_KEY = new NamespacedKey("cyberente", "network_npc_yaw");

    private NpcFigure() {}

    /**
     * On the region of the place.
     *
     * @param mark called before it is in the world
     */
    static void spawn(Location place, Consumer<Mannequin> mark) {
        place.setPitch(0);
        place.getWorld().spawn(place, Mannequin.class, npc -> {
            npc.getPersistentDataContainer()
                    .set(PLACE_KEY, PersistentDataType.LIST.doubles(), List.of(place.x(), place.y(), place.z()));
            npc.setPersistent(true);
            npc.setRemoveWhenFarAway(false);
            npc.setInvulnerable(true);
            npc.setImmovable(true);
            npc.setGravity(false);
            npc.setSilent(true);
            npc.setCollidable(false);
            npc.setCanPickupItems(false);
            mark.accept(npc);
        });
    }

    /** Where it belongs, also if something has pushed it away. On its thread. */
    static Optional<Location> home(Mannequin npc) {
        PersistentDataContainer data = npc.getPersistentDataContainer();
        List<Double> place = data.get(PLACE_KEY, PersistentDataType.LIST.doubles());
        if (place == null || place.size() != 3) return Optional.empty();
        Location home = npc.getLocation().set(place.get(0), place.get(1), place.get(2));
        if (!data.has(YAW_KEY)) data.set(YAW_KEY, PersistentDataType.FLOAT, home.getYaw());
        home.setRotation(data.getOrDefault(YAW_KEY, PersistentDataType.FLOAT, home.getYaw()), 0);
        return Optional.of(home);
    }
}
