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

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.bukkit.Chunk;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.jspecify.annotations.Nullable;

/**
 * The entities of the NPCs in {@link NpcsFile} and what becomes of them: keeps the file up to date while chunks are loaded,
 * NPCs are killed or missing. The job of an NPC is the UUID of its entity.
 */
final class PlacedNpcs implements NpcGroup, Listener {

    private static final NamespacedKey MARK = new NamespacedKey("cyberente", "npc");

    /** Marks of {@code /server npc} and {@code /bank npc} up to 3.1.6; the first one has the server. */
    private static final NamespacedKey OLD_SERVER_MARK = new NamespacedKey("cyberente", "network_server");

    private static final NamespacedKey OLD_BANK_MARK = new NamespacedKey("cyberente", "bank_npc");

    /** On a figure that is seen in the place of an NPC: the UUID of that one. */
    private static final NamespacedKey STAND_IN_MARK = new NamespacedKey("cyberente", "npc_stand_in");

    /** How far away an admin can look at an NPC. */
    private static final int LOOK_DISTANCE = 8;

    private final Logger logger;
    private final TaskScheduler scheduler;
    private final NpcsFile file;
    private final NpcRole role;

    private final Map<String, Mannequin> loaded = new ConcurrentHashMap<>();

    /** Those that were not in their chunk. */
    private final Set<String> missing = ConcurrentHashMap.newKeySet();

    PlacedNpcs(Logger logger, TaskScheduler scheduler, NpcsFile file, NpcRole role) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.file = file;
        this.role = role;
    }

    // region Placing
    /**
     * Where the player stands, looking the same way. On the player's thread.
     *
     * @return empty if another plugin does not allow it
     */
    Optional<SavedNpc> create(Player player, NpcKind kind, String target) {
        Location place = player.getLocation();
        String[] id = new String[1];
        NpcFigure.spawn(place, npc -> {
            npc.getPersistentDataContainer().set(MARK, PersistentDataType.BOOLEAN, true);
            id[0] = npc.getUniqueId().toString();
            this.file.add(id[0], kind.id(), target, NpcPlace.of(place));
        });
        if (this.loaded.containsKey(id[0])) return this.file.find(id[0]);
        this.file.remove(id[0]);
        return Optional.empty();
    }

    /** From now on it is one of these, with a kind that needs no target. On its thread. */
    void adopt(Mannequin npc, NpcKind kind) {
        npc.getPersistentDataContainer().set(MARK, PersistentDataType.BOOLEAN, true);
        String id = npc.getUniqueId().toString();
        if (this.file.find(id).isEmpty()) {
            Location home = NpcFigure.home(npc).orElseGet(npc::getLocation);
            logAdded(this.file.add(id, kind.id(), "", NpcPlace.of(home)));
        }
        live(npc, id);
    }

    /** What is done to the figure is done to the NPC. */
    static void standIn(Entity figure, Mannequin npc) {
        figure.getPersistentDataContainer()
                .set(STAND_IN_MARK, PersistentDataType.STRING, npc.getUniqueId().toString());
    }

    /**
     * The NPC the player looks at. On the player's thread. {@link Player#getTargetEntity} does not find them, because
     * nobody bumps into them.
     */
    Optional<String> lookedAt(Player player) {
        Location eyes = player.getEyeLocation();
        RayTraceResult hit = eyes.getWorld()
                .rayTrace(
                        eyes,
                        eyes.getDirection(),
                        LOOK_DISTANCE,
                        FluidCollisionMode.NEVER,
                        true,
                        0,
                        entity -> jobOf(entity) != null);
        return Optional.ofNullable(hit).map(RayTraceResult::getHitEntity).map(this::jobOf);
    }

    /**
     * Takes the NPC away, from any thread.
     *
     * @return false if it may still stand in a chunk that is not loaded
     */
    boolean remove(String id) {
        Mannequin npc = this.loaded.get(id);
        if (npc != null) {
            this.scheduler.runOn(npc, npc::remove, null);
            return true;
        }
        if (!isGone(id)) return false;
        this.missing.remove(id);
        this.file.remove(id);
        return true;
    }

    /** Whether it is known not to be where it should be. */
    boolean isMissing(String id) {
        return this.missing.contains(id);
    }

    private boolean isGone(String id) {
        return isMissing(id)
                || this.file.find(id).flatMap(npc -> npc.place().location()).isEmpty();
    }
    // endregion

    // region Entities
    @Override
    public @Nullable String jobOf(Entity entity) {
        if (!(entity instanceof Mannequin)) return null;
        PersistentDataContainer data = entity.getPersistentDataContainer();
        String original = data.get(STAND_IN_MARK, PersistentDataType.STRING);
        if (original != null) return original;
        boolean marked = data.has(MARK) || data.has(OLD_SERVER_MARK) || data.has(OLD_BANK_MARK);
        return marked ? entity.getUniqueId().toString() : null;
    }

    /** Whether it is one of these, whatever it does. */
    boolean isNpc(Entity entity) {
        return jobOf(entity) != null && !isStandIn(entity);
    }

    private static boolean isStandIn(Entity entity) {
        return entity.getPersistentDataContainer().has(STAND_IN_MARK);
    }

    @Override
    public void live(Mannequin npc, String id) {
        if (isStandIn(npc)) return;
        Location home = NpcFigure.home(npc).orElseGet(npc::getLocation);
        NpcPlace place = NpcPlace.of(home);
        if (this.file.find(id).isPresent()) this.file.change(id, saved -> saved.withPlace(place));
        else takeOver(npc, id, place);
        this.missing.remove(id);
        // Handed over while it comes into the world
        if (this.loaded.put(id, npc) == npc) return;
        this.scheduler.runOnTimer(npc, new NpcLife(npc, id, this.role, home), null, 1, NpcLife.PERIOD_TICKS);
    }

    /** From before the file, or the file is lost. */
    private void takeOver(Mannequin npc, String id, NpcPlace place) {
        PersistentDataContainer data = npc.getPersistentDataContainer();
        String server = data.get(OLD_SERVER_MARK, PersistentDataType.STRING);
        SavedNpc added;
        if (server != null) added = this.file.add(id, Npcs.SERVER_KIND, server, place);
        else added = this.file.add(id, data.has(OLD_BANK_MARK) ? Npcs.BANK_KIND : "", "", place);
        logAdded(added);
    }

    private void logAdded(SavedNpc added) {
        this.logger.info("Added NPC " + added.number() + " to " + NpcsFile.FILE_NAME + ": "
                + (added.kind().isEmpty() ? "nobody knows what it did" : added.job()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(EntityRemoveFromWorldEvent event) {
        String id = jobOf(event.getEntity());
        if (id != null) this.loaded.remove(id, event.getEntity());
    }

    /** Also for {@code /kill} and other plugins. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent event) {
        if (event.getCause() == EntityRemoveEvent.Cause.UNLOAD) return;
        String id = jobOf(event.getEntity());
        if (id == null || isStandIn(event.getEntity())) return;
        this.file.remove(id).ifPresent(npc -> this.logger.info("NPC " + npc.number() + " is gone (" + npc.job() + ")"));
    }

    /** Whoever should be in this chunk but is not was lost, for example with a new world of the same name. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(EntitiesLoadEvent event) {
        Chunk chunk = event.getChunk();
        String world = event.getWorld().getName();
        Set<String> present = event.getEntities().stream()
                .map(entity -> entity.getUniqueId().toString())
                .collect(Collectors.toSet());
        this.file.all().forEach(entry -> {
            String id = entry.getKey();
            if (!entry.getValue().place().isInChunk(world, chunk.getX(), chunk.getZ())) return;
            if (present.contains(id) || this.loaded.containsKey(id) || !this.missing.add(id)) return;
            this.logger.warning(
                    "NPC " + entry.getValue().number() + " is not where it should be, /npc list can remove it");
        });
    }
    // endregion
}
