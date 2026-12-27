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

import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/**
 * NPCs of one kind that do something when a player clicks them. They are normal entities saved with their chunk and
 * known by a mark, so nothing has to be loaded or remembered.
 */
public final class ClickNpcs {

    /** x, y and z where it was placed; fixed like the marks of the kinds. */
    private static final NamespacedKey PLACE_KEY = new NamespacedKey("cyberente", "network_npc_place");

    /** How often an NPC goes back to its place; only pistons move it at all. */
    private static final long PLACE_PERIOD_TICKS = 20;

    private static final double PLACE_TOLERANCE_SQUARED = 0.0001;

    /** How far away {@link #remove} looks. */
    private static final double REMOVE_DISTANCE = 8;

    private final TaskScheduler scheduler;
    private final NamespacedKey mark;

    /**
     * @param mark name of the mark that tells what an NPC does. Never change it: NPCs in the worlds would lose their job
     */
    public ClickNpcs(TaskScheduler scheduler, String mark) {
        this.scheduler = scheduler;
        this.mark = new NamespacedKey("cyberente", mark);
    }

    /** What the NPC was created for, null for every other entity. */
    @Nullable String jobOf(Entity entity) {
        if (!(entity instanceof Mannequin)) return null;
        return entity.getPersistentDataContainer().get(this.mark, PersistentDataType.STRING);
    }

    /**
     * Where the player stands, looking the same way. On the player's thread.
     *
     * @param description below the name
     */
    public void create(Player player, String job, Component name, Component description) {
        Location location = player.getLocation();
        location.setPitch(0);
        player.getWorld().spawn(location, Mannequin.class, npc -> {
            npc.getPersistentDataContainer().set(this.mark, PersistentDataType.STRING, job);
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
            npc.customName(name);
            npc.setCustomNameVisible(true);
            npc.setDescription(description);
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

    /** Removes the nearest NPC with this job; on the player's thread. */
    public boolean remove(Player player, String job) {
        Location location = player.getLocation();
        Optional<Entity> nearest = player.getNearbyEntities(REMOVE_DISTANCE, REMOVE_DISTANCE, REMOVE_DISTANCE).stream()
                .filter(entity -> job.equals(jobOf(entity)))
                .min(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(location)));
        nearest.ifPresent(npc -> this.scheduler.runOn(npc, npc::remove, null));
        return nearest.isPresent();
    }
}
