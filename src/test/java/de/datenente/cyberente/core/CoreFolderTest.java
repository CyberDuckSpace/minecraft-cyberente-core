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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.configuration.MySQLConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoreFolderTest {

    private static final String LOGIN = "{\"password\" :\t\"secret\"}\r\n\n";

    @TempDir
    Path plugins;

    private Path old;
    private Path own;
    private CoreFolder folder;

    private final Logger logger = Logger.getAnonymousLogger();
    private final List<String> log = new ArrayList<>();

    @BeforeEach
    void theFolderOfCyberEnte() throws IOException {
        this.old = Files.createDirectory(this.plugins.resolve("CyberEnte"));
        this.own = this.plugins.resolve("CyberEnte-Core");
        this.folder = new CoreFolder(this.logger, this.own);
        this.logger.setFilter(line -> {
            this.log.add(line.getMessage());
            return false;
        });
    }

    @Test
    void takesItsFilesAndLeavesTheOthers() throws IOException {
        write(this.old, "core.json", "core");
        write(this.old, "core-messages.json", "texts of the core");
        write(this.old, "updater.json", "updates");
        write(this.old, "config.json", "cyberente");
        write(this.old, "messages.json", "texts of cyberente");
        write(this.old, "inventory/journal/a.json", "items");
        this.folder.takeOver();
        assertEquals("core", read(this.own, "config.json"));
        assertEquals("texts of the core", read(this.own, "messages.json"));
        assertEquals("updates", read(this.own, "updater.json"));
        assertEquals("items", read(this.own, "inventory/journal/a.json"));
        assertEquals("cyberente", read(this.old, "config.json"));
        assertEquals("texts of cyberente", read(this.old, "messages.json"));
        assertFalse(Files.exists(this.old.resolve("updater.json")));
        this.folder.takeOver();
        assertEquals("core", read(this.own, "config.json"));
    }

    @Test
    void neverOverwrites() throws IOException {
        write(this.old, "updater.json", "old");
        write(this.own, "updater.json", "new");
        this.folder.takeOver();
        assertEquals("new", read(this.own, "updater.json"));
        assertEquals("old", read(this.old, "updater.json"));
    }

    @Test
    void aNewServerHasNothingToMove() {
        this.folder.takeOver();
        this.folder.takeOverWorlds();
        assertEquals(this.own.resolve("database.json"), this.folder.databaseFile());
        assertFalse(Files.exists(this.own));
    }

    // region Login of the database
    @Test
    void theLoginGetsItsNewNameInBothFolders() throws IOException {
        for (Path folder : List.of(this.own, this.old)) {
            // Not what Gson would write, so nobody may write it again
            write(folder, "mysql.json", LOGIN);
            Path before = folder.resolve("mysql.json");
            boolean posix = Files.getFileStore(folder).supportsFileAttributeView("posix");
            if (posix) Files.setPosixFilePermissions(before, PosixFilePermissions.fromString("rw-------"));
            this.folder.takeOver();
            Path file = this.folder.databaseFile();
            assertEquals(this.own.resolve("database.json"), file);
            assertEquals(LOGIN, Files.readString(file));
            if (posix) assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
            assertFalse(Files.exists(before));
            assertEquals(1, this.log.size(), "one line about it");
            assertFalse(this.log.getFirst().contains("secret"));
            assertEquals(file, this.folder.databaseFile(), "the next start");
            assertEquals(1, this.log.size());
            Files.delete(file);
            this.log.clear();
        }
    }

    @Test
    void theNewNameCountsIfThereAreBoth() throws IOException {
        write(this.own, "database.json", "new");
        write(this.own, "mysql.json", "old");
        write(this.old, "mysql.json", "very old");
        assertEquals(this.own.resolve("database.json"), this.folder.databaseFile());
        assertEquals("new", read(this.own, "database.json"));
        assertEquals("old", read(this.own, "mysql.json"));
        assertEquals("very old", read(this.old, "mysql.json"));
        assertEquals(2, this.log.size());
        assertTrue(this.log.getFirst().contains(this.own.resolve("mysql.json") + " is not used"), this.log.getFirst());
    }

    @Test
    void theLoginOfTheOwnFolderIsTheNewerOne() throws IOException {
        write(this.own, "mysql.json", "new");
        write(this.old, "mysql.json", "old");
        assertEquals("new", Files.readString(this.folder.databaseFile()));
        assertEquals("old", read(this.old, "mysql.json"));
    }

    @Test
    void aLoginThatCannotBeRenamedIsReadWhereItIs() throws IOException {
        write(this.own, "mysql.json", "{\"username\": \"ente\", \"password\": \"secret\"}");
        Assumptions.assumeTrue(Files.getFileStore(this.own).supportsFileAttributeView("posix"));
        Files.setPosixFilePermissions(this.own, PosixFilePermissions.fromString("r-xr-xr-x"));
        try {
            Assumptions.assumeFalse(Files.isWritable(this.own), "root may do everything");
            Path file = this.folder.databaseFile();
            assertEquals(this.own.resolve("mysql.json"), file);
            MySQLConfig config = new MySQLConfig(this.logger, file);
            assertEquals("ente", config.getStorage().getUsername());
        } finally {
            Files.setPosixFilePermissions(this.own, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
        assertFalse(Files.exists(this.own.resolve("database.json")));
        assertEquals(1, this.log.size());
    }

    @Test
    void aNewServerGetsOnlyTheNewFile() throws IOException {
        new MySQLConfig(this.logger, this.folder.databaseFile());
        try (Stream<Path> files = Files.list(this.own)) {
            assertEquals(List.of(this.own.resolve("database.json")), files.toList());
        }
    }
    // endregion

    @Test
    void theWorldsOfVeryOldVersionsComeLater() throws IOException {
        write(this.old, "storage.json", "worlds");
        this.folder.takeOver();
        assertTrue(Files.exists(this.old.resolve("storage.json")), "CyberEnte reads it first");
        this.folder.takeOverWorlds();
        assertEquals("worlds", read(this.own, "worlds.json"));
    }

    @Test
    void allOrNothing() throws IOException {
        write(this.old, "core.json", "core");
        write(this.old, "inventory/journal/a.json", "items");
        Path locked = this.old.resolve("inventory");
        Assumptions.assumeTrue(Files.getFileStore(this.old).supportsFileAttributeView("posix"));
        Files.createDirectories(this.own);
        // A folder can only be moved by those who may write in it
        Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("r-xr-xr-x"));
        try {
            Assumptions.assumeFalse(Files.isWritable(locked), "root may do everything");
            assertThrows(UncheckedIOException.class, this.folder::takeOver);
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
        assertEquals("core", read(this.old, "core.json"));
        assertFalse(Files.exists(this.own.resolve("config.json")));
    }

    private static void write(Path folder, String name, String text) throws IOException {
        Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private static String read(Path folder, String name) throws IOException {
        return Files.readString(folder.resolve(name));
    }
}
