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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/**
 * NPCs that send players to a server. They are normal entities saved with their chunk and known by a mark, so nothing
 * has to be loaded or remembered.
 */
final class ServerNpcs {

    /** Fixed like the other marks of CyberEnte: NPCs in the worlds would lose their job with another one. */
    private static final NamespacedKey SERVER_KEY = new NamespacedKey("cyberente", "network_server");

    /** x, y and z where it was placed. */
    private static final NamespacedKey PLACE_KEY = new NamespacedKey("cyberente", "network_npc_place");

    /** How often an NPC goes back to its place; only pistons move it at all. */
    private static final long PLACE_PERIOD_TICKS = 20;

    private static final double PLACE_TOLERANCE_SQUARED = 0.0001;

    /** How far away {@code /server npc remove} looks. */
    private static final double REMOVE_DISTANCE = 8;

    private final TaskScheduler scheduler;
    private final Messages messages;

    ServerNpcs(TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** Where the NPC sends players, null for every other entity. */
    @Nullable String serverOf(Entity entity) {
        if (!(entity instanceof Mannequin)) return null;
        return entity.getPersistentDataContainer().get(SERVER_KEY, PersistentDataType.STRING);
    }

    /** Where the player stands, looking the same way. On the player's thread. */
    void create(Player player, String server) {
        Location location = player.getLocation();
        location.setPitch(0);
        player.getWorld().spawn(location, Mannequin.class, npc -> {
            npc.getPersistentDataContainer().set(SERVER_KEY, PersistentDataType.STRING, server);
            npc.getPersistentDataContainer()
                    .set(
                            PLACE_KEY,
                            PersistentDataType.LIST.doubles(),
                            List.of(location.x(), location.y(), location.z()));
            npc.setPersistent(true);
            npc.setRemoveWhenFarAway(false);
            npc.setInvulnerable(true);
            npc.setImmovable(true);
            npc.setGravity(false);
            npc.setSilent(true);
            npc.setCollidable(false);
            npc.setCanPickupItems(false);
            npc.customName(this.messages.text("network.npc.name", server));
            npc.setCustomNameVisible(true);
            npc.setDescription(this.messages.text("network.npc.description"));
        });
    }

    /** Once the entity is in the world, on its thread; ends when it is unloaded. */
    void keepInPlace(Entity npc) {
        List<Double> place = npc.getPersistentDataContainer().get(PLACE_KEY, PersistentDataType.LIST.doubles());
        if (place == null || place.size() != 3) return;
        this.scheduler.runOnTimer(
                npc,
                handle -> {
                    Location now = npc.getLocation();
                    Location home = now.clone().set(place.get(0), place.get(1), place.get(2));
                    if (now.distanceSquared(home) > PLACE_TOLERANCE_SQUARED) npc.teleportAsync(home);
                },
                null,
                PLACE_PERIOD_TICKS,
                PLACE_PERIOD_TICKS);
    }

    /** Removes the nearest NPC of the server; on the player's thread. */
    boolean remove(Player player, String server) {
        Location location = player.getLocation();
        Optional<Entity> nearest = player.getNearbyEntities(REMOVE_DISTANCE, REMOVE_DISTANCE, REMOVE_DISTANCE).stream()
                .filter(entity -> server.equals(serverOf(entity)))
                .min(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(location)));
        nearest.ifPresent(npc -> this.scheduler.runOn(npc, npc::remove, null));
        return nearest.isPresent();
    }
}
