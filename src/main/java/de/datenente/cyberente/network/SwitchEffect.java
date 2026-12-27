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

import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

/**
 * What everybody sees before a player leaves for another server: light winds up around the player, then a burst. Only
 * packets, nothing is changed on the player, so nothing is left behind if the switch fails.
 */
final class SwitchEffect {

    private static final int STEP_TICKS = 2;
    private static final int STEPS = 18;
    private static final int ARMS = 3;
    private static final double RADIUS = 0.9;
    private static final double HEIGHT = 2.2;
    private static final double TURNS = 1.5;

    private static final Title.Times TIMES =
            Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(500));

    private final TaskScheduler scheduler;
    private final Set<UUID> running = ConcurrentHashMap.newKeySet();

    SwitchEffect(TaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    /**
     * On the player's thread. Does nothing while it runs for this player already.
     *
     * @param done afterwards on the player's thread, not if the player has left
     * @return whether it has started
     */
    boolean play(Player player, Component title, Runnable done) {
        UUID id = player.getUniqueId();
        if (!this.running.add(id)) return false;
        player.showTitle(Title.title(Component.empty(), title, TIMES));
        sound(player, Sound.BLOCK_PORTAL_TRIGGER, 0.4f, 1.6f);
        int[] step = {0};
        TaskHandle task = this.scheduler.runOnTimer(
                player,
                handle -> {
                    if (step[0] < STEPS) {
                        wind(player, step[0]++);
                        return;
                    }
                    handle.cancel();
                    this.running.remove(id);
                    burst(player);
                    done.run();
                },
                () -> this.running.remove(id),
                1,
                STEP_TICKS);
        if (task == null) this.running.remove(id);
        return task != null;
    }

    private static void wind(Player player, int step) {
        double progress = (double) step / STEPS;
        Location feet = player.getLocation();
        for (int arm = 0; arm < ARMS; arm++) {
            double angle = 2 * Math.PI * (progress * TURNS + (double) arm / ARMS);
            Location point = feet.clone().add(Math.cos(angle) * RADIUS, progress * HEIGHT, Math.sin(angle) * RADIUS);
            particles(player, Particle.END_ROD, point, 1, 0, 0);
        }
        particles(player, Particle.PORTAL, feet.add(0, 1, 0), 8, 0.4, 0.5);
    }

    private static void burst(Player player) {
        particles(player, Particle.REVERSE_PORTAL, player.getLocation().add(0, 1, 0), 60, 0.4, 0.1);
        sound(player, Sound.ENTITY_PLAYER_TELEPORT, 1f, 1f);
    }

    private static void particles(
            Player player, Particle particle, Location location, int count, double spread, double speed) {
        for (Player viewer : viewers(player)) {
            viewer.spawnParticle(particle, location, count, spread, spread, spread, speed);
        }
    }

    private static void sound(Player player, Sound sound, float volume, float pitch) {
        for (Player viewer : viewers(player)) {
            viewer.playSound(player.getLocation(), sound, SoundCategory.PLAYERS, volume, pitch);
        }
    }

    /** The player and everybody who sees the player: somebody hidden must not be given away. */
    private static Set<Player> viewers(Player player) {
        Set<Player> viewers = new HashSet<>(player.getTrackedBy());
        viewers.add(player);
        return viewers;
    }
}
