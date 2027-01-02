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

import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.plugin.Plugin;

/**
 * Flights of a camera through the world, for everything that wants to show players something:
 *
 * <pre>{@code
 * CameraPath path = new CameraPath(List.of(
 *         CameraFrame.looking(0, far, house), CameraFrame.looking(60, near, house).withPause(20)));
 * flights.start(player, FlightPlan.of(world, path).ending(end -> messages.send(player, WELCOME)));
 * }</pre>
 *
 * The player is a spectator meanwhile. He always comes back as he was, also after a crash: {@link BeforeFlight}.
 */
public final class CameraFlights {

    private final Plugin plugin;
    private final TaskScheduler scheduler;
    private final BedrockPlayers bedrockPlayers;
    private final SavedFlights saved;

    /** Also of those who are on their way back. */
    private final Map<UUID, CameraFlight> flights = new ConcurrentHashMap<>();

    /** @param folder of {@code camera-flights.json} */
    public CameraFlights(Plugin plugin, Path folder, TaskScheduler scheduler, BedrockPlayers bedrockPlayers) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.bedrockPlayers = bedrockPlayers;
        this.saved = new SavedFlights(plugin.getLogger(), folder, scheduler::runAsync);
    }

    /** In {@code onEnable} of Core. */
    public void start() {
        Bukkit.getPluginManager().registerEvents(new FlightListener(this, this.scheduler), this.plugin);
    }

    /** The flights with a name. */
    public SavedFlights saved() {
        return this.saved;
    }

    /** Why this player cannot fly now; empty if he can. Ask before {@link #start}. On his thread. */
    public Optional<FlightProblem> problem(Player player) {
        if (this.bedrockPlayers.isBedrock(player)) return Optional.of(FlightProblem.BEDROCK);
        if (of(player).isPresent() || BeforeFlight.isSaved(player)) return Optional.of(FlightProblem.BUSY);
        return player.isDead() ? Optional.of(FlightProblem.DEAD) : Optional.empty();
    }

    /**
     * On the thread of the player.
     *
     * @throws IllegalStateException if there is a {@link #problem}
     */
    public CameraFlight start(Player player, FlightPlan plan) {
        problem(player).ifPresent(problem -> {
            throw new IllegalStateException("no flight now: " + problem);
        });
        UUID id = player.getUniqueId();
        CameraFlight flight =
                new CameraFlight(this.plugin, this.scheduler, player, plan, over -> this.flights.remove(id, over));
        this.flights.put(id, flight);
        flight.start();
        return flight;
    }

    /** The flight he is in, or on his way back from. From any thread. */
    public Optional<CameraFlight> of(Player player) {
        return Optional.ofNullable(this.flights.get(player.getUniqueId()));
    }

    /**
     * The plugin stops. On Paper everybody is back at once. On Folia nobody can be moved then, so they come back with the next
     * join.
     */
    public void stop(boolean isFolia) {
        this.saved.stop();
        if (isFolia) return;
        this.flights.values().forEach(CameraFlight::removeCamera);
        this.flights.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!BeforeFlight.isSaved(player) || player.isDead()) continue;
            player.setSpectatorTarget(null);
            boolean isBack = BeforeFlight.home(player)
                    .map(home -> player.teleport(home, TeleportCause.PLUGIN))
                    .orElse(false);
            if (isBack) BeforeFlight.land(player);
        }
    }
}
