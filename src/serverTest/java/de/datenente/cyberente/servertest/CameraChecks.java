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
package de.datenente.cyberente.servertest;

import static de.datenente.cyberente.servertest.ServerTestPlugin.eventually;
import static de.datenente.cyberente.servertest.ServerTestPlugin.isTrue;

import de.datenente.cyberente.camera.CameraFlight;
import de.datenente.cyberente.camera.CameraFlights;
import de.datenente.cyberente.camera.CameraFrame;
import de.datenente.cyberente.camera.CameraPath;
import de.datenente.cyberente.camera.FlightEnd;
import de.datenente.cyberente.camera.FlightPlan;
import de.datenente.cyberente.core.CyberEnteCore;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/** Camera flights, with real players. */
final class CameraChecks {

    private static final Vector VIEW = new Vector(30, 190, 30);

    /** About a second and a half. */
    private static final CameraPath SHORT = new CameraPath(List.of(
            CameraFrame.looking(0, new Vector(60, 210, 60), VIEW),
            CameraFrame.looking(15, new Vector(50, 205, 60), VIEW).withPause(5),
            CameraFrame.looking(10, new Vector(45, 202, 50), VIEW)));

    private static final CameraPath LONG = new CameraPath(List.of(
            CameraFrame.looking(0, new Vector(60, 210, 60), VIEW),
            CameraFrame.looking(1200, new Vector(20, 205, 60), VIEW)));

    private final CoreServerTest test;
    private final CameraFlights flights;
    private final Queue<FlightEnd> ends = new ConcurrentLinkedQueue<>();

    CameraChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.flights = core.getCameraFlights();
    }

    void run() {
        this.test.check("camera: a flight ends where the player was, as he was", this::fliesAndComesBack);
        this.test.check("camera: he lands where the plugin wants", this::landsElsewhere);
        this.test.check("camera: who sneaks gets out", this::sneaksOut);
        this.test.check("camera: who quits in the middle is back with the next join", this::quits);
        this.test.check("camera: who dies in a flight plays as before and keeps his things", this::dies);
        this.test.check("camera: who is taken to another world stays there", this::isTakenAway);
        this.test.check("camera: nobody flies twice", this::fliesOnce);
    }

    private static World world() {
        return Bukkit.getWorlds().getFirst();
    }

    private static Location home() {
        return new Location(world(), 40.5, 200, 40.5, 90, 10);
    }

    // region Players
    /** On a block in the air, in the creative mode and flying. */
    private TestPlayer joined(String name) throws Exception {
        this.ends.clear();
        TestPlayer player = TestPlayer.joined(this.test, name);
        try {
            Location floor = home().subtract(0, 1, 0);
            floor.getWorld().getChunkAtAsync(floor).get();
            this.test.onRegion(floor, () -> {
                floor.getBlock().setType(Material.STONE);
                return true;
            });
            player.teleport(home());
            player.act(() -> {
                player.player().setGameMode(GameMode.CREATIVE);
                player.player().setFlying(true);
                player.player().getInventory().setItem(4, ItemStack.of(Material.DIAMOND, 3));
                return true;
            });
            return player;
        } catch (Exception | AssertionError failure) {
            player.close();
            throw failure;
        }
    }

    private CameraFlight start(TestPlayer player, FlightPlan plan) throws Exception {
        return player.act(() -> this.flights.start(player.player(), plan.ending(this.ends::add)));
    }

    private TestPlayer inFlight(String name) throws Exception {
        TestPlayer player = joined(name);
        try {
            start(player, FlightPlan.of(world(), LONG));
            eventually(() -> isLooking(player), "no flight");
            return player;
        } catch (Exception | AssertionError failure) {
            player.close();
            throw failure;
        }
    }

    private static boolean isLooking(TestPlayer player) throws Exception {
        return player.act(() -> player.player().getGameMode() == GameMode.SPECTATOR
                && player.player().getSpectatorTarget() instanceof ItemDisplay);
    }

    private static void isBack(TestPlayer player, Location place) throws Exception {
        eventually(
                () -> player.act(() -> player.player().getGameMode() == GameMode.CREATIVE), "he is still a spectator");
        player.act(() -> {
            Player now = player.player();
            isTrue(now.getWorld().equals(place.getWorld()), "he is in " + now.getWorld());
            isTrue(now.getLocation().distance(place) < 1, "he is at " + now.getLocation());
            isTrue(now.getAllowFlight() && now.isFlying(), "he does not fly any more");
            isTrue(ItemStack.of(Material.DIAMOND, 3).equals(now.getInventory().getItem(4)), "his things are gone");
            return true;
        });
    }

    private void ended(FlightEnd how) throws Exception {
        eventually(() -> !this.ends.isEmpty(), "nobody hears of the end");
        isTrue(List.copyOf(this.ends).equals(List.of(how)), "it ended " + this.ends);
    }
    // endregion

    private void fliesAndComesBack() throws Exception {
        Queue<Location> places = new ConcurrentLinkedQueue<>();
        try (TestPlayer player = joined("CameraGuest")) {
            start(player, FlightPlan.of(world(), SHORT).moving(places::add));
            eventually(() -> isLooking(player), "no flight");
            Entity camera = player.act(() -> {
                Entity seen = Objects.requireNonNull(player.player().getSpectatorTarget());
                isTrue(!seen.isPersistent() && !seen.isVisibleByDefault(), "others see the camera");
                return seen;
            });
            ended(FlightEnd.FINISHED);
            isBack(player, home());
            Vector end = SHORT.frames().getLast().place();
            eventually(
                    () -> this.test.onRegion(end.toLocation(world()), () -> !camera.isValid()),
                    "the camera is still there");
            isTrue(
                    places.stream().anyMatch(place -> place.toVector().distance(end) < 0.01),
                    "the camera has not arrived");
        }
    }

    private void landsElsewhere() throws Exception {
        Location landing = home().add(0.3, 0, 0.3);
        try (TestPlayer player = joined("CameraLander")) {
            start(player, FlightPlan.of(world(), SHORT).landingAt(landing));
            ended(FlightEnd.FINISHED);
            isBack(player, landing);
        }
    }

    private void sneaksOut() throws Exception {
        try (TestPlayer player = inFlight("CameraSneaker")) {
            player.act(() -> {
                player.player().setSpectatorTarget(null);
                return true;
            });
            ended(FlightEnd.LEFT);
            isBack(player, home());
        }
    }

    private void quits() throws Exception {
        try (TestPlayer player = inFlight("CameraQuitter")) {
            player.quit();
            ended(FlightEnd.QUIT);
            player.join();
            isBack(player, home());
        }
    }

    private void dies() throws Exception {
        try (TestPlayer player = inFlight("CameraVictim")) {
            player.die();
            ended(FlightEnd.DIED);
            player.respawn();
            eventually(
                    () -> player.act(() -> player.player().getGameMode() == GameMode.CREATIVE),
                    "he is still a spectator");
            isTrue(player.act(() -> player.count(ItemStack.of(Material.DIAMOND))) == 3, "his things are gone");
            isTrue(player.act(() -> this.flights.problem(player.player())).isEmpty(), "he cannot fly again");
        }
    }

    private void isTakenAway() throws Exception {
        World nether = Bukkit.getWorlds().get(1);
        try (TestPlayer player = inFlight("CameraTraveller")) {
            player.teleport(nether);
            ended(FlightEnd.TAKEN_AWAY);
            player.act(() -> {
                isTrue(
                        player.player().getWorld().equals(nether),
                        "he is in " + player.player().getWorld());
                isTrue(player.player().getGameMode() == GameMode.CREATIVE, "he is still a spectator");
                return true;
            });
        }
    }

    private void fliesOnce() throws Exception {
        try (TestPlayer player = inFlight("CameraDouble")) {
            isTrue(player.act(() -> this.flights.problem(player.player())).isPresent(), "he could fly twice");
            player.act(() -> this.flights.of(player.player()).orElseThrow()).cancel();
            ended(FlightEnd.CANCELLED);
            isBack(player, home());
            isTrue(player.act(() -> this.flights.problem(player.player())).isEmpty(), "he cannot fly again");
        }
    }
}
