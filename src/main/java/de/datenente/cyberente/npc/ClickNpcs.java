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
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/**
 * NPCs a plugin places itself, without {@code /npc}. They are normal entities saved with their chunk and known by a mark,
 * so nothing has to be loaded or remembered. What admins place is an {@link NpcKind}.
 */
public final class ClickNpcs implements NpcGroup {

    /** How far away {@link #remove} looks. */
    private static final double REMOVE_DISTANCE = 8;

    private final TaskScheduler scheduler;
    private final NamespacedKey mark;
    private final NpcRole role;

    /**
     * @param mark name of the mark that tells what an NPC does. Never change it: NPCs in the worlds would lose their job
     */
    public ClickNpcs(TaskScheduler scheduler, String mark, NpcRole role) {
        this.scheduler = scheduler;
        this.role = role;
        this.mark = new NamespacedKey("cyberente", mark);
    }

    /** What the NPC was created for, null for every other entity. */
    @Override
    public @Nullable String jobOf(Entity entity) {
        if (!(entity instanceof Mannequin)) return null;
        return entity.getPersistentDataContainer().get(this.mark, PersistentDataType.STRING);
    }

    /** Where the player stands, looking the same way. On the player's thread. */
    public void create(Player player, String job) {
        NpcFigure.spawn(
                player.getLocation(),
                npc -> npc.getPersistentDataContainer().set(this.mark, PersistentDataType.STRING, job));
    }

    /** Its life ends when it is unloaded. */
    @Override
    public void live(Mannequin npc, String job) {
        NpcFigure.home(npc)
                .ifPresent(home -> this.scheduler.runOnTimer(
                        npc, new NpcLife(npc, job, this.role, home), null, 1, NpcLife.PERIOD_TICKS));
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
