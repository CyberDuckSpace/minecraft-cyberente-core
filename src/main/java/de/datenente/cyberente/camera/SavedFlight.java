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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.World;

/**
 * A flight with a name, see {@link SavedFlights}. While somebody builds it, it may have fewer than two frames. Changes give a
 * new one.
 *
 * @param worldName where it is; the world may not be loaded
 * @param frames every one but the first has a time, {@link #USUAL_TICKS} if it had none
 */
public record SavedFlight(String worldName, List<CameraFrame> frames) {

    /** Three seconds. */
    public static final int USUAL_TICKS = 60;

    public static final int MAX_FRAMES = 100;

    public SavedFlight {
        if (worldName.isBlank()) throw new IllegalArgumentException("a flight needs a world");
        if (frames.size() > MAX_FRAMES) throw new IllegalArgumentException("too many frames");
        List<CameraFrame> timed = new ArrayList<>(frames);
        timed.replaceAll(frame -> frame.ticks() == 0 ? frame.withTicks(USUAL_TICKS) : frame);
        if (!timed.isEmpty()) timed.addFirst(timed.removeFirst().withTicks(0));
        frames = List.copyOf(timed);
    }

    /** Empty as long as there are not two frames. */
    public Optional<CameraPath> path() {
        return this.frames.size() < 2 ? Optional.empty() : Optional.of(new CameraPath(this.frames));
    }

    /** Empty while it is not loaded. */
    public Optional<World> world() {
        return Optional.ofNullable(Bukkit.getWorld(this.worldName));
    }

    // region Changes
    /**
     * In the middle it shares the time of the part it comes into, so everything after it stays at its time.
     *
     * @param index what it gets; from 0 to the number of frames
     */
    public SavedFlight with(int index, CameraFrame frame) {
        List<CameraFrame> changed = new ArrayList<>(this.frames);
        if (index > 0 && index < changed.size()) {
            CameraFrame next = changed.get(index);
            int first = Math.max(1, next.ticks() / 2);
            changed.set(index, next.withTicks(Math.max(1, next.ticks() - first)));
            changed.add(index, frame.withTicks(first));
        } else {
            changed.add(index, frame);
        }
        return new SavedFlight(this.worldName, changed);
    }

    public SavedFlight withChanged(int index, CameraFrame frame) {
        List<CameraFrame> changed = new ArrayList<>(this.frames);
        changed.set(index, frame);
        return new SavedFlight(this.worldName, changed);
    }

    /** The way from the frame before to the one after it takes as long as with it. */
    public SavedFlight without(int index) {
        List<CameraFrame> changed = new ArrayList<>(this.frames);
        CameraFrame removed = changed.remove(index);
        if (index > 0 && index < changed.size()) {
            CameraFrame next = changed.get(index);
            changed.set(index, next.withTicks(Math.min(CameraFrame.MAX_TICKS, next.ticks() + removed.ticks())));
        }
        return new SavedFlight(this.worldName, changed);
    }
    // endregion
}
