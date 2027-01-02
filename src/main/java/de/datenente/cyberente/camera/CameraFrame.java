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

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;

/**
 * Where a camera is at one moment of a flight and where it looks.
 *
 * @param ticks how long it takes from the frame before; means nothing in the first one
 * @param pause how many ticks the camera stands still here
 * @param pitch from -90 (up) to 90 (down)
 */
public record CameraFrame(int ticks, int pause, double x, double y, double z, float yaw, float pitch) {

    /** Ten minutes, for a part as well as for a pause. */
    public static final int MAX_TICKS = 10 * 60 * 20;

    private static final float STRAIGHT_UP = -90;
    private static final float STRAIGHT_DOWN = 90;

    /** @throws IllegalArgumentException if the numbers make no sense */
    public CameraFrame {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw)) {
            throw new IllegalArgumentException("a frame needs a place");
        }
        if (!(pitch >= STRAIGHT_UP && pitch <= STRAIGHT_DOWN)) {
            throw new IllegalArgumentException("the pitch is not between -90 and 90");
        }
        if (ticks < 0 || ticks > MAX_TICKS || pause < 0 || pause > MAX_TICKS) {
            throw new IllegalArgumentException("a time is below 0 or longer than ten minutes");
        }
    }

    /** @param eyes the camera itself, not the feet of somebody */
    public static CameraFrame of(int ticks, Location eyes) {
        return new CameraFrame(
                ticks, 0, eyes.getX(), eyes.getY(), eyes.getZ(), Location.normalizeYaw(eyes.getYaw()), eyes.getPitch());
    }

    /** At a place, and looks at another one. */
    public static CameraFrame looking(int ticks, Vector place, Vector view) {
        return of(ticks, place.toLocation(null).setDirection(view.clone().subtract(place)));
    }

    public CameraFrame withTicks(int ticks) {
        return new CameraFrame(ticks, this.pause, this.x, this.y, this.z, this.yaw, this.pitch);
    }

    public CameraFrame withPause(int pause) {
        return new CameraFrame(this.ticks, pause, this.x, this.y, this.z, this.yaw, this.pitch);
    }

    public Vector place() {
        return new Vector(this.x, this.y, this.z);
    }

    public Location in(World world) {
        return new Location(world, this.x, this.y, this.z, this.yaw, this.pitch);
    }
}
