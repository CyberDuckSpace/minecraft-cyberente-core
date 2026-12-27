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

import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.updater.PluginEntry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpaceSwitchTest {

    private static final Logger LOGGER = Logger.getLogger(SpaceSwitchTest.class.getName());
    private static final String UPDATER = """
            {"configVersion": 13, "cyberente": [
              {"plugin": "CyberEnte", "source": "github", "repo": "a/b", "asset": "a.jar"},
              {"plugin": "CyberEnte-Space", "source": "github", "repo": "a/c", "asset": "c.jar"}]}
            """;

    @TempDir
    Path plugins;

    private Path own;

    @BeforeEach
    void folders() throws IOException {
        this.own = Files.createDirectory(this.plugins.resolve("CyberEnte-Core"));
        Files.createDirectory(this.plugins.resolve("CyberEnte"));
    }

    @Test
    void aServerWithoutSpaceStaysWithoutIt() throws IOException {
        assertEquals(List.of("CyberEnte"), installs("{\"installSpace\": false}"));
    }

    @Test
    void otherwiseSpaceIsInstalled() throws IOException {
        assertEquals(List.of("CyberEnte", "CyberEnte-Space"), installs("{\"installSpace\": true}"));
        assertEquals(List.of("CyberEnte", "CyberEnte-Space"), installs("{}"));
    }

    @Test
    void aNewServerNeedsNoFile() {
        SpaceSwitch.takeOver(new CoreFolder(LOGGER, this.own), LOGGER);
        assertFalse(Files.exists(this.own.resolve(UpdaterConfig.FILE_NAME)));
    }

    /** What the updater installs with this config.json of CyberEnte. */
    private List<String> installs(String cyberEnte) throws IOException {
        Files.writeString(this.plugins.resolve("CyberEnte/config.json"), cyberEnte);
        Files.writeString(this.own.resolve(UpdaterConfig.FILE_NAME), UPDATER);
        SpaceSwitch.takeOver(new CoreFolder(LOGGER, this.own), LOGGER);
        return new UpdaterConfig(LOGGER, this.own)
                .getOwnEntries().stream()
                        .filter(PluginEntry::installMissing)
                        .map(PluginEntry::plugin)
                        .toList();
    }
}
