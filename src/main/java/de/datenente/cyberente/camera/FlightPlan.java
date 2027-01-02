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

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * A flight for {@link CameraFlights#start}:
 *
 * <pre>{@code
 * FlightPlan.of(world, path).landingAt(place).ending(end -> goOn(player, end))
 * }</pre>
 *
 * @param landing where the player is after it; null for where he was before
 * @param home where he is with the next join if he leaves the server in the middle; null for where he was before
 * @param departure how he gets to the start
 * @param onMove where the camera goes next, about ten times in a second. On its thread, not that of the player
 * @param onEnd exactly once, on the thread of the player: he is back then and plays as before, except for {@link FlightEnd#DIED}
 *     and {@link FlightEnd#QUIT}. Not while the server stops
 */
public record FlightPlan(
        World world,
        CameraPath path,
        @Nullable Location landing,
        @Nullable Location home,
        Departure departure,
        Consumer<Location> onMove,
        Consumer<FlightEnd> onEnd) {

    /** For example a moment of darkness before it, like {@code TravelFade#depart} of CyberEnte. */
    @FunctionalInterface
    public interface Departure {

        /**
         * @param journey brings him there and says whether he arrived, on his thread
         * @return completes in any case
         */
        CompletableFuture<Boolean> depart(Player player, Location target, Supplier<CompletableFuture<Boolean>> journey);
    }

    public static FlightPlan of(World world, CameraPath path) {
        return new FlightPlan(
                world, path, null, null, (player, target, journey) -> journey.get(), place -> {}, end -> {});
    }

    public FlightPlan landingAt(Location place) {
        return new FlightPlan(this.world, this.path, place.clone(), this.home, this.departure, this.onMove, this.onEnd);
    }

    public FlightPlan homeAt(Location place) {
        return new FlightPlan(
                this.world, this.path, this.landing, place.clone(), this.departure, this.onMove, this.onEnd);
    }

    public FlightPlan departing(Departure how) {
        return new FlightPlan(this.world, this.path, this.landing, this.home, how, this.onMove, this.onEnd);
    }

    public FlightPlan moving(Consumer<Location> listener) {
        return new FlightPlan(this.world, this.path, this.landing, this.home, this.departure, listener, this.onEnd);
    }

    public FlightPlan ending(Consumer<FlightEnd> listener) {
        return new FlightPlan(this.world, this.path, this.landing, this.home, this.departure, this.onMove, listener);
    }
}
