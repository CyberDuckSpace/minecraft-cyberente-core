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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.core.VersionCheck.Installed;
import de.datenente.cyberente.updater.Version;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class VersionCheckTest {

    private static final String CORE = "CyberEnte-Core";
    private static final String SPACE = "CyberEnte-Space";

    private static List<String> problems(Installed... plugins) {
        return VersionCheck.problems(List.of(plugins));
    }

    private static Installed core(String version) {
        return new Installed(CORE, version, Map.of("CyberEnte", "6.0.0", SPACE, "3.0.0"));
    }

    @Test
    void namesTheOldPluginAndTheVersionItNeeds() {
        Installed space = new Installed(SPACE, "3.1.0", Map.of(CORE, "7.1.0"));
        assertEquals(
                List.of("CyberEnte-Core 7.0.0 is too old: CyberEnte-Space 3.1.0 needs CyberEnte-Core 7.1.0 or newer."
                        + " Starting anyway, errors can follow until it is updated."),
                problems(core("7.0.0"), space));
    }

    @Test
    void theCoreKnowsPluginsThatDoNotKnowTheCheck() {
        List<String> problems = problems(core("7.0.0"), new Installed("CyberEnte", "5.3.4", Map.of()));
        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().startsWith("CyberEnte 5.3.4 is too old"), problems.getFirst());
    }

    @Test
    void sameAndNewerVersionsFit() {
        Installed space = new Installed(SPACE, "3.0.0", Map.of(CORE, "7.0.0", "CyberEnte", "6.0.0"));
        assertEquals(List.of(), problems(core("7.0.0"), new Installed("CyberEnte", "10.0.0", Map.of()), space));
    }

    @Test
    void missingPluginsAndUnknownVersionsAreNoProblem() {
        assertEquals(List.of(), problems(core("7.0.0")));
        assertEquals(List.of(), problems(core("7.0.0"), new Installed("CyberEnte", "unknown", Map.of())));
        assertEquals(
                List.of(),
                problems(core("7.0.0"), new Installed("CyberEnte", "6.0.0", Map.of(CORE, "${coreVersion}"))));
    }

    @Test
    void readsTheFilesOfThePlugins() {
        Logger logger = mock();
        new VersionCheck(logger).warn(new Plugin[] {
            plugin("Other", "1", null),
            plugin(CORE, "7.0.0", "CyberEnte=6.0.0"),
            plugin("CyberEnte", "5.3.4", null),
            plugin(SPACE, "3.1.0", "# Comment\nCyberEnte-Core=7.0.0\nCyberEnte=6.0.0\n")
        });
        String end = " or newer. Starting anyway, errors can follow until it is updated.";
        verify(logger).warning("CyberEnte 5.3.4 is too old: CyberEnte-Core 7.0.0 needs CyberEnte 6.0.0" + end);
        verify(logger).warning("CyberEnte 5.3.4 is too old: CyberEnte-Space 3.1.0 needs CyberEnte 6.0.0" + end);
        verifyNoMoreInteractions(logger);
    }

    @Test
    void theBuildFillsInTheVersions() throws IOException {
        Properties content = new Properties();
        try (InputStream file = VersionCheck.class.getResourceAsStream("/" + VersionCheck.FILE)) {
            content.load(file);
        }
        assertEquals(2, content.size());
        content.values()
                .forEach(version -> assertTrue(Version.parse((String) version).isPresent(), version.toString()));
    }

    private static Plugin plugin(String name, String version, @Nullable String needs) {
        Plugin plugin = mock(RETURNS_DEEP_STUBS);
        when(plugin.getName()).thenReturn(name);
        when(plugin.getPluginMeta().getVersion()).thenReturn(version);
        when(plugin.getResource(VersionCheck.FILE))
                .thenReturn(needs == null ? null : new ByteArrayInputStream(needs.getBytes(StandardCharsets.UTF_8)));
        return plugin;
    }
}
