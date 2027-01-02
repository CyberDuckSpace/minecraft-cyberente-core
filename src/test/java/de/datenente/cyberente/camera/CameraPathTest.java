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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class CameraPathTest {

    private static final double MOMENT = 0.01;

    /** With a part that is much faster than the next one, and over the south. */
    private static final CameraPath PATH = new CameraPath(List.of(
            new CameraFrame(0, 0, 0, 0, 0, 170, 0),
            new CameraFrame(10, 0, 5, 3, 0, -170, 80),
            new CameraFrame(30, 0, 10, 0, 4, -150, 90),
            new CameraFrame(20, 15, -3, 7, 4, 60, 85),
            new CameraFrame(40, 5, 0, 0, 0, 10, -90)));

    private static void isAt(CameraFrame frame, Location place) {
        assertEquals(0, place.toVector().distance(frame.place()), 0.001);
        assertEquals(0, turn(frame.yaw(), place.getYaw()), 0.001);
        assertEquals(frame.pitch(), place.getPitch(), 0.001);
    }

    private static double turn(double from, double to) {
        return Math.IEEEremainder(to - from, 360);
    }

    @Test
    void itIsInEveryFrameAtItsTime() {
        List<Integer> times = List.of(0, 10, 40, 60, 115);
        for (int i = 0; i < times.size(); i++) {
            assertEquals(times.get(i), PATH.arrival(i));
            isAt(PATH.frames().get(i), PATH.at(null, times.get(i)));
        }
        assertEquals(120, PATH.ticks());
    }

    @Test
    void itStandsStillBeforeAfterAndInAPause() {
        isAt(PATH.frames().getFirst(), PATH.at(null, -5));
        isAt(PATH.frames().get(3), PATH.at(null, 67.5));
        isAt(PATH.frames().get(3), PATH.at(null, 75));
        isAt(PATH.frames().getLast(), PATH.at(null, 118));
        isAt(PATH.frames().getLast(), PATH.at(null, 500));
    }

    @Test
    void itWaitsAtTheStart() {
        CameraPath path =
                new CameraPath(List.of(new CameraFrame(0, 20, 1, 2, 3, 0, 0), new CameraFrame(10, 0, 4, 5, 6, 0, 0)));
        isAt(path.frames().getFirst(), path.at(null, 20));
        isAt(path.frames().getLast(), path.at(null, 30));
        assertEquals(30, path.ticks());
    }

    private static Vector speed(double ticks) {
        return PATH.at(null, ticks + MOMENT)
                .toVector()
                .subtract(PATH.at(null, ticks).toVector())
                .multiply(1 / MOMENT);
    }

    private static Vector turning(double ticks) {
        Location here = PATH.at(null, ticks);
        Location then = PATH.at(null, ticks + MOMENT);
        return new Vector(turn(here.getYaw(), then.getYaw()), then.getPitch() - here.getPitch(), 0)
                .multiply(1 / MOMENT);
    }

    /** Not in a frame either, and not around a pause. */
    @Test
    void speedAndTurningNeverJump() {
        for (double tick = 0; tick < PATH.ticks(); tick += 0.1) {
            double change = speed(tick + 0.1).distance(speed(tick));
            assertTrue(change < 0.1, "jerks by " + change + " at " + tick);
            double turned = turning(tick + 0.1).distance(turning(tick));
            assertTrue(turned < 1, "turns in a jerk by " + turned + " at " + tick);
        }
    }

    @Test
    void itStartsEndsAndPausesSlowly() {
        for (double tick : new double[] {0, 60 - MOMENT, 75, 115 - MOMENT}) {
            assertTrue(speed(tick).length() < 0.01, "too fast at " + tick);
        }
    }

    @Test
    void itTurnsTheShortWayAround() {
        assertTrue(Math.abs(PATH.at(null, 5).getYaw()) > 165);
    }

    /** From 80 to 90 to 85 degrees a swing would look over the back. */
    @Test
    void itNeverStandsOnItsHead() {
        for (double tick = 0; tick < PATH.ticks(); tick += 0.1) {
            double pitch = PATH.at(null, tick).getPitch();
            assertTrue(pitch >= -90 && pitch <= 90, pitch + " at " + tick);
        }
        assertTrue(PATH.at(null, 39).getPitch() > 88);
    }

    @Test
    void aFrameLooksAtAPlace() {
        CameraFrame frame = CameraFrame.looking(20, new Vector(0, 10, 0), new Vector(0, 0, 10));
        assertEquals(0, frame.yaw(), 0.001);
        assertEquals(45, frame.pitch(), 0.001);
        assertEquals(20, frame.ticks());
    }

    @Test
    void refusesWhatIsNoFlight() {
        CameraFrame frame = new CameraFrame(0, 0, 0, 0, 0, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> new CameraPath(List.of(frame)));
        assertThrows(IllegalArgumentException.class, () -> new CameraPath(List.of(frame, frame)));
        assertThrows(IllegalArgumentException.class, () -> frame.withTicks(-1));
        assertThrows(IllegalArgumentException.class, () -> frame.withPause(CameraFrame.MAX_TICKS + 1));
        assertThrows(IllegalArgumentException.class, () -> new CameraFrame(0, 0, 0, 0, 0, 0, 91));
        assertThrows(IllegalArgumentException.class, () -> new CameraFrame(0, 0, Double.NaN, 0, 0, 0, 0));
    }
}
