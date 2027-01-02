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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SavedFlightsTest {

    private static final Logger LOGGER = Logger.getLogger(SavedFlightsTest.class.getName());

    private static final SavedFlight FLIGHT = new SavedFlight(
            "world",
            List.of(new CameraFrame(0, 10, 1.5, 64, -3, 90, 20), new CameraFrame(50, 0, 8, 70.25, 0, -45.5f, -10)));

    @TempDir
    Path folder;

    private SavedFlights open() {
        return new SavedFlights(LOGGER, this.folder, Runnable::run);
    }

    @Test
    void remembersEverything() {
        open().save("Intro", FLIGHT);
        SavedFlights again = open();
        assertEquals(List.of("intro"), again.names());
        assertEquals(FLIGHT, again.find("INTRO").orElseThrow());
        assertFalse(Files.exists(this.folder.resolve(FlightsFile.FILE_NAME + ".tmp")));
    }

    @Test
    void changesAndDeletes() {
        SavedFlights flights = open();
        flights.save("intro", FLIGHT);
        assertEquals(
                1,
                flights.change("intro", flight -> flight.without(0))
                        .orElseThrow()
                        .frames()
                        .size());
        assertEquals(1, open().find("intro").orElseThrow().frames().size());
        assertTrue(flights.change("other", flight -> flight).isEmpty());
        assertTrue(flights.delete("Intro"));
        assertFalse(flights.delete("intro"));
        assertTrue(open().names().isEmpty());
    }

    /** One mistake costs neither the other flights nor the one with the mistake. */
    @Test
    void readsWhatMakesSense() throws IOException {
        Path file = this.folder.resolve(FlightsFile.FILE_NAME);
        Files.writeString(file, """
                {"flights": {"Short": {"worldName": "world", "frames": [{"x": 1}, {"x": 2, "ticks": 0}]},
                             "steep": {"worldName": "world", "frames": [{"pitch": 200}]},
                             "nowhere": {"frames": []}, "listless": {"worldName": "world"},
                             "words": {"worldName": "world", "frames": "none"}, "nothing": null}}""");
        SavedFlights flights = open();
        assertEquals(List.of("short"), flights.names());
        CameraPath path = flights.find("short").orElseThrow().path().orElseThrow();
        assertEquals(SavedFlight.USUAL_TICKS, path.ticks());
        flights.save("intro", FLIGHT);
        assertTrue(Files.readString(file).contains("steep"));
        assertEquals(List.of("intro", "short"), open().names());
    }

    @Test
    void writesOnlyChangesAndOnAnotherThread() {
        List<Runnable> writes = new ArrayList<>();
        SavedFlights flights = new SavedFlights(LOGGER, this.folder, writes::add);
        flights.save("intro", FLIGHT);
        flights.change("intro", flight -> flight);
        assertEquals(1, writes.size());
        assertTrue(open().names().isEmpty());
        flights.stop();
        assertEquals(1, open().names().size());
    }

    @Test
    void namesAreOneWord() {
        assertTrue(SavedFlights.isValidName("Intro_2"));
        assertFalse(SavedFlights.isValidName("zwei Wörter"));
        assertFalse(SavedFlights.isValidName(""));
        assertThrows(IllegalArgumentException.class, () -> open().save("a b", FLIGHT));
    }

    // region A flight while it is built
    private static CameraFrame at(int x, int ticks) {
        return new CameraFrame(ticks, 0, x, 0, 0, 0, 0);
    }

    private static List<Integer> times(SavedFlight flight) {
        return flight.frames().stream().map(CameraFrame::ticks).toList();
    }

    @Test
    void whatComesAfterANewFrameStaysAtItsTime() {
        SavedFlight flight = new SavedFlight("world", List.of(at(0, 7), at(1, 50), at(2, 30)));
        assertEquals(List.of(0, 50, 30), times(flight));
        assertEquals(List.of(0, 25, 25, 30), times(flight.with(1, at(9, 60))));
        assertEquals(List.of(0, 50, 30, 60), times(flight.with(3, at(9, 60))));
        assertEquals(List.of(0, 60, 50, 30), times(flight.with(0, at(9, 60)).withChanged(1, at(0, 60))));
        assertEquals(List.of(0, 1, 1), times(new SavedFlight("world", List.of(at(0, 0), at(1, 1))).with(1, at(9, 60))));
    }

    @Test
    void whatComesAfterARemovedFrameStaysAtItsTime() {
        SavedFlight flight = new SavedFlight("world", List.of(at(0, 0), at(1, 50), at(2, 30)));
        assertEquals(List.of(0, 80), times(flight.without(1)));
        assertEquals(List.of(0, 50), times(flight.without(2)));
        assertEquals(List.of(0, 30), times(flight.without(0)));
        assertTrue(flight.without(0).without(0).path().isEmpty());
        assertTrue(flight.without(0).without(0).without(0).frames().isEmpty());
    }
    // endregion
}
