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
package de.datenente.cyberente.camera;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Where a player was before a flight and how he played. Saved on him, together with what the flight changes: after a crash both
 * are there or none. On the thread of the player.
 */
final class BeforeFlight {

    private static final NamespacedKey BEFORE = key("before_camera_flight");

    private static final NamespacedKey MODE = key("mode");
    private static final NamespacedKey MAY_FLY = key("may_fly");
    private static final NamespacedKey FLIES = key("flies");
    private static final NamespacedKey WORLD = key("world");
    private static final NamespacedKey PLACE = key("place");

    /** x, y, z, yaw and pitch. */
    private static final int PLACE_SIZE = 5;

    private BeforeFlight() {}

    private static NamespacedKey key(String name) {
        return new NamespacedKey("cyberente", name);
    }

    /** Whether a flight has changed something that is not put right yet. */
    static boolean isSaved(Player player) {
        return player.getPersistentDataContainer().has(BEFORE);
    }

    /** @param home where he belongs if he does not land */
    static void save(Player player, Location home) {
        PersistentDataContainer data = player.getPersistentDataContainer();
        PersistentDataContainer before = data.getAdapterContext().newPersistentDataContainer();
        before.set(MODE, PersistentDataType.STRING, player.getGameMode().name());
        before.set(MAY_FLY, PersistentDataType.BOOLEAN, player.getAllowFlight());
        before.set(FLIES, PersistentDataType.BOOLEAN, player.isFlying());
        before.set(WORLD, PersistentDataType.STRING, home.getWorld().getUID().toString());
        before.set(
                PLACE,
                PersistentDataType.LIST.doubles(),
                List.of(home.x(), home.y(), home.z(), (double) home.getYaw(), (double) home.getPitch()));
        data.set(BEFORE, PersistentDataType.TAG_CONTAINER, before);
    }

    /** Empty if nothing is saved or its world is not there. */
    static Optional<Location> home(Player player) {
        PersistentDataContainer before = saved(player).orElse(null);
        if (before == null) return Optional.empty();
        String id = before.get(WORLD, PersistentDataType.STRING);
        List<Double> numbers = before.get(PLACE, PersistentDataType.LIST.doubles());
        World world = id == null ? null : Bukkit.getWorld(UUID.fromString(id));
        if (world == null || numbers == null || numbers.size() != PLACE_SIZE) return Optional.empty();
        return Optional.of(new Location(
                world,
                numbers.get(0),
                numbers.get(1),
                numbers.get(2),
                numbers.get(3).floatValue(),
                numbers.get(4).floatValue()));
    }

    private static Optional<PersistentDataContainer> saved(Player player) {
        return Optional.ofNullable(player.getPersistentDataContainer().get(BEFORE, PersistentDataType.TAG_CONTAINER));
    }

    /** Lets him play as before. If somebody has given him another game mode meanwhile, he keeps that. */
    static void land(Player player) {
        PersistentDataContainer before = saved(player).orElse(null);
        if (before == null) return;
        player.getPersistentDataContainer().remove(BEFORE);
        if (player.getGameMode() != GameMode.SPECTATOR) return;
        player.setSpectatorTarget(null);
        player.setGameMode(
                GameMode.valueOf(before.getOrDefault(MODE, PersistentDataType.STRING, GameMode.SURVIVAL.name())));
        boolean mayFly = before.getOrDefault(MAY_FLY, PersistentDataType.BOOLEAN, false);
        player.setAllowFlight(mayFly);
        player.setFlying(mayFly && before.getOrDefault(FLIES, PersistentDataType.BOOLEAN, false));
        player.setFallDistance(0);
    }
}
