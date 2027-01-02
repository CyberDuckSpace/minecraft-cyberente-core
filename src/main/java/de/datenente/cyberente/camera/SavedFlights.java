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

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.Executor;
import java.util.function.UnaryOperator;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * The flights of this server by name, saved in {@code camera-flights.json}. From any thread; upper and lower case of a name
 * are the same.
 */
public final class SavedFlights {

    /** What Brigadier takes as one word. */
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private final FlightsFile file;
    private final Executor writer;
    private final Map<String, SavedFlight> flights;

    /** @param writer runs what writes the file */
    SavedFlights(Logger logger, Path dataDirectory, Executor writer) {
        this.file = new FlightsFile(logger, dataDirectory);
        this.writer = writer;
        this.flights = new TreeMap<>(this.file.read());
    }

    public static boolean isValidName(String name) {
        return NAME.matcher(normalize(name)).matches();
    }

    public static String normalize(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    /** Sorted. */
    public synchronized List<String> names() {
        return List.copyOf(this.flights.keySet());
    }

    public synchronized Optional<SavedFlight> find(String name) {
        return Optional.ofNullable(this.flights.get(normalize(name)));
    }

    /**
     * New, or instead of the one with this name.
     *
     * @throws IllegalArgumentException if the name is not valid
     */
    public synchronized void save(String name, SavedFlight flight) {
        if (!isValidName(name)) throw new IllegalArgumentException("not a name for a flight");
        put(normalize(name), flight);
    }

    /** @return how it is now; empty if there is no such flight */
    public synchronized Optional<SavedFlight> change(String name, UnaryOperator<SavedFlight> change) {
        SavedFlight before = this.flights.get(normalize(name));
        if (before == null) return Optional.empty();
        SavedFlight after = change.apply(before);
        if (!after.equals(before)) put(normalize(name), after);
        return Optional.of(after);
    }

    private void put(String name, SavedFlight flight) {
        this.flights.put(name, flight);
        this.file.put(name, flight);
        this.writer.execute(this.file::write);
    }

    /** @return false if there is none with this name */
    public synchronized boolean delete(String name) {
        if (this.flights.remove(normalize(name)) == null) return false;
        this.file.remove(normalize(name));
        this.writer.execute(this.file::write);
        return true;
    }

    /** Writes what is not saved yet. */
    void stop() {
        this.file.write();
    }
}
