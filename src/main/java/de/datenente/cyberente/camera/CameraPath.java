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
import org.bukkit.Location;
import org.bukkit.World;

/**
 * The way of a camera. It goes through every frame at its time, and neither its speed nor its turning changes in a jump (cubic
 * Hermite curves). It starts and ends slowly, and the same around a pause. It never looks further up or down than its frames.
 *
 * @param frames at least two; the first begins at once
 */
public record CameraPath(List<CameraFrame> frames) {

    /** Flatter than this a curve between two frames never leaves their range. */
    private static final double STEEPEST = 3;

    /** @throws IllegalArgumentException if this is no way */
    public CameraPath {
        if (frames.size() < 2) throw new IllegalArgumentException("a flight needs a start and an end");
        if (frames.stream().skip(1).anyMatch(frame -> frame.ticks() == 0)) {
            throw new IllegalArgumentException("every part of a flight needs its time");
        }
        frames = List.copyOf(frames);
    }

    /** How long it takes, with all pauses. */
    public int ticks() {
        int last = this.frames.size() - 1;
        return arrival(last) + this.frames.get(last).pause();
    }

    /** When the camera gets to a frame; its pause begins then. */
    public int arrival(int index) {
        int ticks = 0;
        for (int i = 1; i <= index; i++) {
            ticks += this.frames.get(i - 1).pause() + this.frames.get(i).ticks();
        }
        return ticks;
    }

    /** @param ticks since the start; before it and after the end the camera stands there */
    public Location at(World world, double ticks) {
        double since = Math.max(0, ticks);
        for (int next = 1; next < this.frames.size(); next++) {
            CameraFrame from = this.frames.get(next - 1);
            since -= from.pause();
            if (since <= 0) return from.in(world);
            if (since < this.frames.get(next).ticks()) return between(world, next, since);
            since -= this.frames.get(next).ticks();
        }
        return this.frames.getLast().in(world);
    }

    // region Curve
    private enum Value {
        X,
        Y,
        Z,
        YAW,
        PITCH;

        double of(CameraFrame frame) {
            return switch (this) {
                case X -> frame.x();
                case Y -> frame.y();
                case Z -> frame.z();
                case YAW -> frame.yaw();
                case PITCH -> frame.pitch();
            };
        }

        /** The short way around. */
        double between(CameraFrame from, CameraFrame to) {
            double change = of(to) - of(from);
            return this == YAW ? Math.IEEEremainder(change, 360) : change;
        }
    }

    /** @param next the frame it is on its way to */
    private Location between(World world, int next, double since) {
        return new Location(
                world,
                value(Value.X, next, since),
                value(Value.Y, next, since),
                value(Value.Z, next, since),
                Location.normalizeYaw((float) value(Value.YAW, next, since)),
                Location.normalizePitch((float) value(Value.PITCH, next, since)));
    }

    private double value(Value value, int next, double since) {
        CameraFrame from = this.frames.get(next - 1);
        CameraFrame to = this.frames.get(next);
        double part = since / to.ticks();
        double square = part * part;
        double cube = square * part;
        return value.of(from)
                + (3 * square - 2 * cube) * value.between(from, to)
                + (cube - 2 * square + part) * to.ticks() * speed(value, next - 1)
                + (cube - square) * to.ticks() * speed(value, next);
    }

    /** In a frame, per tick: that of the shorter part before and after it counts more. */
    private double speed(Value value, int index) {
        if (index == 0 || index == this.frames.size() - 1) return 0;
        CameraFrame here = this.frames.get(index);
        if (here.pause() > 0) return 0;
        CameraFrame after = this.frames.get(index + 1);
        double before = value.between(this.frames.get(index - 1), here) / here.ticks();
        double then = value.between(here, after) / after.ticks();
        double speed = (before * after.ticks() + then * here.ticks()) / (here.ticks() + after.ticks());
        return value == Value.PITCH ? withoutSwing(speed, before, then) : speed;
    }

    /** Otherwise a camera that looks straight down would swing over and stand on its head. */
    private static double withoutSwing(double speed, double before, double then) {
        if (before * then <= 0) return 0;
        double most = STEEPEST * Math.min(Math.abs(before), Math.abs(then));
        return Math.clamp(speed, -most, most);
    }
    // endregion
}
