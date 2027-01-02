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

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/** {@code plugins/CyberEnte-Core/camera-flights.json}, for {@link SavedFlights}. From any thread. */
final class FlightsFile extends JsonDocument<FlightsObject> {

    static final String FILE_NAME = "camera-flights.json";

    private final Object writing = new Object();
    private boolean changed;

    FlightsFile(Logger logger, Path dataDirectory) {
        super(logger, dataDirectory, FlightsObject.class, FILE_NAME);
    }

    @Override
    protected FlightsObject newStorage() {
        return new FlightsObject();
    }

    /** What somebody wrote by hand may be incomplete. */
    @Override
    public void loadContent() {
        Map<String, JsonElement> byName = new LinkedHashMap<>();
        if (this.getStorage().getFlights() != null) {
            this.getStorage().getFlights().forEach((name, flight) -> byName.put(SavedFlights.normalize(name), flight));
        }
        this.getStorage().setFlights(byName);
    }

    /** All that make sense; the others stay in the file. */
    synchronized Map<String, SavedFlight> read() {
        Map<String, SavedFlight> flights = new LinkedHashMap<>();
        this.getStorage()
                .getFlights()
                .forEach((name, json) -> read(name, json).ifPresent(flight -> flights.put(name, flight)));
        return flights;
    }

    private Optional<SavedFlight> read(String name, JsonElement json) {
        try {
            return Optional.ofNullable(this.getGson().fromJson(json, SavedFlight.class));
        } catch (JsonParseException ex) {
            warnAbout(name, ex);
        } catch (RuntimeException ex) {
            // Gson wraps what the constructor of a record throws: a missing list, a place that is none
            warnAbout(name, ex.getCause() == null ? ex : ex.getCause());
        }
        return Optional.empty();
    }

    private void warnAbout(String name, Throwable problem) {
        this.getPluginLogger()
                .warning(FILE_NAME + ": flights/" + name + " cannot be read, "
                        + problem.getClass().getSimpleName());
    }

    synchronized void put(String name, SavedFlight flight) {
        this.getStorage().getFlights().put(name, this.getGson().toJsonTree(flight));
        this.changed = true;
    }

    synchronized void remove(String name) {
        this.getStorage().getFlights().remove(name);
        this.changed = true;
    }

    /** Writes what is not written yet. Nobody waits for the disk, so that is outside of the lock. */
    void write() {
        synchronized (this.writing) {
            String json;
            synchronized (this) {
                if (!this.changed) return;
                this.changed = false;
                json = this.getGson().toJson(this.getStorage());
            }
            try {
                JsonFiles.replace(this.getFile().toPath(), json);
            } catch (IOException ex) {
                this.getPluginLogger().log(Level.SEVERE, "Could not save " + this.getFile(), ex);
                synchronized (this) {
                    this.changed = true;
                }
            }
        }
    }
}
