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

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoreFolderTest {

    @TempDir
    Path plugins;

    private Path old;
    private Path own;
    private CoreFolder folder;

    @BeforeEach
    void theFolderOfCyberEnte() throws IOException {
        this.old = Files.createDirectory(this.plugins.resolve("CyberEnte"));
        this.own = this.plugins.resolve("CyberEnte-Core");
        this.folder = new CoreFolder(Logger.getLogger(CoreFolderTest.class.getName()), this.own);
    }

    @Test
    void takesItsFilesAndLeavesTheOthers() throws IOException {
        write(this.old, "core.json", "core");
        write(this.old, "core-messages.json", "texts of the core");
        write(this.old, "mysql.json", "login");
        write(this.old, "config.json", "cyberente");
        write(this.old, "messages.json", "texts of cyberente");
        write(this.old, "inventory/journal/a.json", "items");
        this.folder.takeOver();
        assertEquals("core", read(this.own, "config.json"));
        assertEquals("texts of the core", read(this.own, "messages.json"));
        assertEquals("login", read(this.own, "mysql.json"));
        assertEquals("items", read(this.own, "inventory/journal/a.json"));
        assertEquals("cyberente", read(this.old, "config.json"));
        assertEquals("texts of cyberente", read(this.old, "messages.json"));
        assertFalse(Files.exists(this.old.resolve("mysql.json")));
        this.folder.takeOver();
        assertEquals("core", read(this.own, "config.json"));
    }

    @Test
    void neverOverwrites() throws IOException {
        write(this.old, "mysql.json", "old");
        write(this.own, "mysql.json", "new");
        this.folder.takeOver();
        assertEquals("new", read(this.own, "mysql.json"));
        assertEquals("old", read(this.old, "mysql.json"));
    }

    @Test
    void aNewServerHasNothingToMove() {
        this.folder.takeOver();
        this.folder.takeOverWorlds();
        assertFalse(Files.exists(this.own));
    }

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
