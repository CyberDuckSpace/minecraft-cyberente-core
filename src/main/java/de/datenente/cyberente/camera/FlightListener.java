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

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent;
import de.datenente.cyberente.scheduler.TaskScheduler;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

/** Puts everything right when somebody leaves a {@link CameraFlight} in another way than sneaking. */
final class FlightListener implements Listener {

    /** Other plugins may move a player on the join as well. */
    private static final long JOIN_DELAY_TICKS = 5;

    private final CameraFlights flights;
    private final TaskScheduler scheduler;

    FlightListener(CameraFlights flights, TaskScheduler scheduler) {
        this.flights = flights;
        this.scheduler = scheduler;
    }

    /** What he was stays saved on him until he joins again. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.flights.of(event.getPlayer()).ifPresent(flight -> flight.abandon(FlightEnd.QUIT));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!BeforeFlight.isSaved(player)) return;
        this.scheduler.runOnLater(player, () -> bringHome(player), null, JOIN_DELAY_TICKS);
    }

    private void bringHome(Player player) {
        // The dead come back with the respawn
        if (player.isDead() || !BeforeFlight.isSaved(player)) return;
        Location home = BeforeFlight.home(player)
                .orElseGet(() -> Bukkit.getWorlds().getFirst().getSpawnLocation());
        player.teleportAsync(home, TeleportCause.PLUGIN)
                .whenComplete((isBack, problem) -> this.scheduler.runOn(player, () -> BeforeFlight.land(player), null));
    }

    /** Before the death skull of CyberEnte: who only watches loses nothing. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!BeforeFlight.isSaved(player)) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        this.flights.of(player).ifPresent(flight -> flight.abandon(FlightEnd.DIED));
    }

    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent event) {
        BeforeFlight.land(event.getPlayer());
    }

    /** Nobody jumps to other players, as spectators can. */
    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getCause() != TeleportCause.SPECTATE) return;
        if (this.flights.of(event.getPlayer()).isPresent()) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpectate(PlayerStartSpectatingEntityEvent event) {
        this.flights
                .of(event.getPlayer())
                .filter(flight -> !flight.isCamera(event.getNewSpectatorTarget()))
                .ifPresent(flight -> event.setCancelled(true));
    }
}
