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
package de.datenente.cyberente.core;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The folder of the core, {@code plugins/CyberEnte-Core}. Up to 3.1.0 its files were in that of CyberEnte and move here
 * once. A file that is here already is never overwritten.
 */
final class CoreFolder {

    static final String OLD_FOLDER = "CyberEnte";

    /** Up to 3.9.0 of CyberEnte; it also had settings that CyberEnte reads first. */
    private static final String OLD_WORLDS_FILE = "storage.json";

    private static final String WORLDS_FILE = "worlds.json";

    static final String DATABASE_FILE = "database.json";

    /** Up to 6.1.0. */
    static final String OLD_DATABASE_FILE = "mysql.json";

    /** Old names and new ones, folders too. */
    private static final Map<String, String> MOVED = moved();

    private final Logger logger;
    private final Path folder;
    private final Path old;

    /** @param folder the own one, next to that of CyberEnte */
    CoreFolder(Logger logger, Path folder) {
        this.logger = logger;
        this.folder = folder;
        this.old = folder.resolveSibling(OLD_FOLDER);
    }

    private static Map<String, String> moved() {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("core.json", CoreConfig.FILE_NAME);
        names.put("core-messages.json", "messages.json");
        for (String name : new String[] {
            WORLDS_FILE,
            "updater.json",
            "updater.secrets",
            "secrets.json",
            "updater-lock.json",
            "updater-state.json",
            "inventory",
            "backup"
        }) {
            names.put(name, name);
        }
        return names;
    }

    Path path() {
        return this.folder;
    }

    /** The folder of CyberEnte. */
    Path old() {
        return this.old;
    }

    /**
     * Before anything is read. All files or none: with only a part of them the core would start without its settings or
     * the inventories that are not saved yet. The login of the database comes after that, see {@link #databaseFile}.
     *
     * @throws UncheckedIOException if a file cannot be moved; everything is where it was then
     */
    void takeOver() {
        Deque<Path[]> done = new ArrayDeque<>();
        try {
            for (Map.Entry<String, String> names : MOVED.entrySet()) {
                Path from = this.old.resolve(names.getKey());
                Path to = this.folder.resolve(names.getValue());
                if (move(from, to)) done.push(new Path[] {from, to});
            }
        } catch (IOException ex) {
            done.forEach(this::moveBack);
            throw new UncheckedIOException("Could not move the files of the core to " + this.folder, ex);
        }
        if (!done.isEmpty()) {
            this.logger.info("Moved " + done.size() + " files and folders from " + this.old + " to " + this.folder);
        }
    }

    /**
     * The file with the login of the database, before it is read. One with the old name is renamed, from this folder or
     * that of CyberEnte; nobody looks into it. Never fails: without its login the core would start with an empty one.
     *
     * @return the file to read, the old one if it could not be renamed; a new server has none yet
     */
    Path databaseFile() {
        Path file = this.folder.resolve(DATABASE_FILE);
        for (Path from : List.of(this.folder.resolve(OLD_DATABASE_FILE), this.old.resolve(OLD_DATABASE_FILE))) {
            try {
                if (move(from, file)) this.logger.info("Renamed " + from + " to " + file + ", the login is the same");
            } catch (IOException ex) {
                this.logger.log(
                        Level.WARNING, "Could not rename " + from + " to " + file + ", using it where it is", ex);
                return from;
            }
        }
        return file;
    }

    /** The worlds of very old versions, once CyberEnte has taken its settings out of that file. */
    void takeOverWorlds() {
        try {
            if (!Files.exists(this.folder.resolve(WORLDS_FILE))) {
                move(this.old.resolve(OLD_WORLDS_FILE), this.folder.resolve(WORLDS_FILE));
            }
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not move " + OLD_WORLDS_FILE + " to " + this.folder, ex);
        }
    }

    private boolean move(Path from, Path to) throws IOException {
        if (!Files.exists(from)) return false;
        if (Files.exists(to)) {
            this.logger.warning(from + " is not used any more, " + to + " is there already");
            return false;
        }
        Files.createDirectories(this.folder);
        Files.move(from, to);
        return true;
    }

    private void moveBack(Path[] move) {
        try {
            Files.move(move[1], move[0]);
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Could not move " + move[1] + " back to " + move[0], ex);
        }
    }
}
