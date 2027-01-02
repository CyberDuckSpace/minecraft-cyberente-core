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

import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * One player who looks through an invisible entity that nobody else sees and that moves along a {@link CameraPath}. The game of
 * the player makes the steps smooth, without any mod. He gets out by sneaking. See {@link CameraFlights}.
 */
public final class CameraFlight {

    private static final int STEP_TICKS = 2;

    /** A little longer than a step, so the camera never stands still between two. */
    private static final int SMOOTH_TICKS = 3;

    /** The game of the player has to know the entity first. */
    private static final int PATIENCE_TICKS = 60;

    private final Plugin plugin;
    private final TaskScheduler scheduler;
    private final Player player;
    private final FlightPlan plan;
    private final Location landing;
    private final Location home;

    /** Before the caller hears of it, so he can start the next one. */
    private final Consumer<CameraFlight> onOver;

    private final AtomicReference<@Nullable FlightEnd> end = new AtomicReference<>();
    private final AtomicBoolean isFinished = new AtomicBoolean();
    private volatile @Nullable ItemDisplay camera;
    private volatile boolean isLooking;

    /** On the thread of the camera. */
    private int ticks;

    private int waited;

    CameraFlight(
            Plugin plugin, TaskScheduler scheduler, Player player, FlightPlan plan, Consumer<CameraFlight> onOver) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.player = player;
        this.plan = plan;
        Location here = player.getLocation();
        this.landing = plan.landing() == null ? here : plan.landing();
        this.home = plan.home() == null ? here : plan.home();
        this.onOver = onOver;
    }

    public Player player() {
        return this.player;
    }

    /** Whether the camera is gone. He may still be on his way back. */
    public boolean isOver() {
        return this.end.get() != null;
    }

    /** Brings the player to where he lands. From any thread; does nothing if it is over already. */
    public void cancel() {
        end(FlightEnd.CANCELLED);
    }

    // region To the start
    void start() {
        World world = this.plan.world();
        // His eyes are where the camera is, so nothing jumps when he begins to look through it
        Location start = this.plan.path().at(world, 0).subtract(0, this.player.getEyeHeight(true), 0);
        this.plan.departure().depart(this.player, start, () -> takeOff(start)).whenComplete((isThere, problem) -> {
            if (problem != null) this.plugin.getLogger().log(Level.WARNING, "No start of a camera flight", problem);
            boolean hasArrived = problem == null && Boolean.TRUE.equals(isThere);
            this.scheduler.runOn(this.player, () -> arrive(hasArrived), null);
        });
    }

    private CompletableFuture<Boolean> takeOff(Location start) {
        if (isOver() || this.player.isDead()) return CompletableFuture.completedFuture(false);
        this.player.leaveVehicle();
        this.player.eject();
        BeforeFlight.save(this.player, this.home);
        if (!becomeSpectator()) return CompletableFuture.completedFuture(false);
        return this.player.teleportAsync(start, TeleportCause.PLUGIN);
    }

    /** @return false if another plugin does not allow it */
    private boolean becomeSpectator() {
        this.player.setGameMode(GameMode.SPECTATOR);
        return this.player.getGameMode() == GameMode.SPECTATOR;
    }

    private void arrive(boolean isThere) {
        if (isOver()) return;
        // The rules of the world he comes from may have given him another game mode
        if (!isThere || !this.player.getWorld().equals(this.plan.world()) || !becomeSpectator()) {
            end(FlightEnd.FAILED);
            return;
        }
        Location start = this.plan.path().at(this.plan.world(), 0);
        ItemDisplay display = start.getWorld().spawn(start, ItemDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.setVisibleByDefault(false);
            spawned.setTeleportDuration(SMOOTH_TICKS);
        });
        this.camera = display;
        this.player.showEntity(this.plugin, display);
        this.scheduler.runOnTimer(display, this::step, () -> end(FlightEnd.FAILED), STEP_TICKS, STEP_TICKS);
    }
    // endregion

    // region On the way
    private void step(TaskHandle timer) {
        ItemDisplay display = this.camera;
        if (isOver() || display == null) {
            timer.cancel();
            return;
        }
        if (!this.isLooking) {
            lookThrough(display);
            return;
        }
        this.ticks += STEP_TICKS;
        // In another world he keeps the camera until its chunk is gone, which takes long
        boolean isWatching = display.equals(this.player.getSpectatorTarget())
                && display.getWorld().equals(this.player.getWorld());
        if (!isWatching) {
            end(FlightEnd.LEFT);
        } else if (this.ticks >= this.plan.path().ticks() + SMOOTH_TICKS) {
            end(FlightEnd.FINISHED);
        } else {
            Location next = this.plan.path().at(display.getWorld(), this.ticks);
            this.plan.onMove().accept(next.clone());
            display.teleportAsync(next, TeleportCause.PLUGIN);
        }
    }

    private void lookThrough(ItemDisplay display) {
        this.waited += STEP_TICKS;
        if (this.waited >= PATIENCE_TICKS) {
            end(FlightEnd.FAILED);
            return;
        }
        if (!display.getTrackedBy().contains(this.player)) return;
        this.scheduler.runOn(
                this.player,
                () -> {
                    if (isOver() || this.isLooking) return;
                    // On Folia the rules of the world he comes from give him another game mode only now
                    if (!becomeSpectator()) return;
                    this.player.setSpectatorTarget(display);
                    this.isLooking = display.equals(this.player.getSpectatorTarget());
                },
                null);
    }

    boolean isCamera(Entity entity) {
        return entity.equals(this.camera);
    }
    // endregion

    // region The end
    private void end(FlightEnd how) {
        if (!close(how)) return;
        this.scheduler.runOn(this.player, () -> bringBack(how), null);
    }

    /** @return false if it was over before */
    private boolean close(FlightEnd how) {
        if (!this.end.compareAndSet(null, how)) return false;
        ItemDisplay display = this.camera;
        if (display != null) this.scheduler.runOn(display, display::remove, null);
        return true;
    }

    /** He leaves or dies: nobody can bring him anywhere now. On his thread; also if he is on his way back. */
    void abandon(FlightEnd how) {
        close(how);
        finish(how);
    }

    private void bringBack(FlightEnd how) {
        if (!BeforeFlight.isSaved(this.player) || this.player.isDead()) {
            finish(how);
            return;
        }
        this.player.setSpectatorTarget(null);
        boolean wasThere = this.camera != null;
        if (wasThere && !this.player.getWorld().equals(this.plan.world())) {
            BeforeFlight.land(this.player);
            finish(FlightEnd.TAKEN_AWAY);
            return;
        }
        this.player.teleportAsync(this.landing, TeleportCause.PLUGIN).whenComplete((isBack, problem) -> {
            if (problem != null || !Boolean.TRUE.equals(isBack)) {
                this.plugin.getLogger().log(Level.WARNING, "No way back from a camera flight", problem);
            }
            this.scheduler.runOn(
                    this.player,
                    () -> {
                        // Who has died meanwhile plays as before already
                        if (!this.player.isDead()) BeforeFlight.land(this.player);
                        finish(how);
                    },
                    null);
        });
    }

    private void finish(FlightEnd how) {
        if (!this.isFinished.compareAndSet(false, true)) return;
        this.onOver.accept(this);
        this.plan.onEnd().accept(how);
    }
    // endregion

    /** The plugin stops, on the main thread of Paper: there are no tasks any more. */
    void removeCamera() {
        close(FlightEnd.CANCELLED);
        ItemDisplay display = this.camera;
        if (display != null) display.remove();
    }
}
