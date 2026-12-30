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
package de.datenente.cyberente.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.utils.worlds.WorldType;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldsConfigTest {

    static final Logger LOGGER = Logger.getLogger(WorldsConfigTest.class.getName());

    static WorldsConfig config(Path folder, String json) throws IOException {
        Files.writeString(folder.resolve(WorldsConfig.FILE_NAME), json, StandardCharsets.UTF_8);
        return new WorldsConfig(LOGGER, folder, WorldTypes.bundled());
    }

    static String written(Path folder) throws IOException {
        return Files.readString(folder.resolve(WorldsConfig.FILE_NAME), StandardCharsets.UTF_8);
    }

    @Test
    void oldUpdaterKeyIsIgnoredAndDropped(@TempDir Path folder) throws IOException {
        config(folder, "{\"updater\": {\"notify\": false, \"autoDownload\": true, \"checkIntervalHours\": 6}}");
        assertFalse(written(folder).contains("updater"), written(folder));
        assertFalse(written(folder).contains("checkIntervalHours"), written(folder));
    }

    @Test
    void settingsMovedToConfigJsonAreDropped(@TempDir Path folder) throws IOException {
        config(
                folder,
                "{\"worldGroups\": {\"space\": [\"moon\"]}, \"flagMaxPerChunk\": 4, \"restart\": {\"mode\": \"auto\"}}");
        assertFalse(written(folder).contains("flagMaxPerChunk"), written(folder));
        assertFalse(written(folder).contains("restart"), written(folder));
        assertTrue(written(folder).contains("moon"), written(folder));
    }

    @Test
    void oldStorageJsonIsRenamedToWorldsJson(@TempDir Path folder) throws IOException {
        Files.writeString(
                folder.resolve(WorldsConfig.OLD_FILE_NAME),
                "{\"worldGroups\": {\"space\": [\"moon\"]}}",
                StandardCharsets.UTF_8);

        WorldsConfig config = new WorldsConfig(LOGGER, folder, WorldTypes.bundled());

        assertFalse(Files.exists(folder.resolve(WorldsConfig.OLD_FILE_NAME)));
        assertTrue(written(folder).contains("moon"), written(folder));
        assertTrue(config.isSpaceWorld("moon"));
    }

    @Test
    void randomRecipesAreSavedAndSurviveRegisteringAgain(@TempDir Path folder) throws IOException {
        WorldsConfig config = config(folder, "{\"worlds\": {\"chaos\": {\"environment\": \"NORMAL\"}}}");
        assertFalse(config.hasRandomRecipes("chaos"));

        assertTrue(config.setRandomRecipes("chaos", true, 1234L));
        config.setWorld("chaos", World.Environment.NORMAL, null);

        WorldsConfig reloaded = new WorldsConfig(LOGGER, folder, WorldTypes.bundled());
        assertTrue(reloaded.hasRandomRecipes("chaos"));
        assertEquals(1234L, reloaded.getWorld("chaos").getRecipeSeed());
    }

    @Test
    void worldTypesKeepTheirNamesInTheFile(@TempDir Path folder) throws IOException {
        WorldTypes types = WorldTypes.bundled();
        types.register(new WorldType("MOON", null, true));
        Files.writeString(
                folder.resolve(WorldsConfig.FILE_NAME),
                "{\"worlds\": {\"luna\": {\"generator\": \"MOON\", \"environment\": \"NORMAL\"},"
                        + " \"flat\": {\"generator\": \"NONE\", \"environment\": \"NORMAL\"}}}",
                StandardCharsets.UTF_8);
        WorldsConfig config = new WorldsConfig(LOGGER, folder, types);

        assertTrue(config.isSpaceWorld("luna"));
        assertFalse(config.isSpaceWorld("flat"));
        assertTrue(written(folder).contains("\"MOON\""), written(folder));
    }

    @Test
    void unknownWorldTypeStaysInTheFile(@TempDir Path folder) throws IOException {
        WorldsConfig config =
                config(folder, "{\"worlds\": {\"titan\": {\"generator\": \"TITAN\", \"environment\": \"NORMAL\"}}}");

        assertFalse(config.isSpaceWorld("titan"));
        assertTrue(written(folder).contains("\"TITAN\""), written(folder));
    }

    @Test
    void randomRecipesNeedARegisteredWorld(@TempDir Path folder) throws IOException {
        WorldsConfig config = config(folder, "{}");
        assertFalse(config.setRandomRecipes("world", true, null));
        assertFalse(config.hasRandomRecipes("world"));
    }

    static JsonObject writtenTree(Path folder) throws IOException {
        return JsonParser.parseString(written(folder)).getAsJsonObject();
    }

    @Test
    void liveFileIsUpgradedAndKeepsItsWorlds(@TempDir Path folder) throws IOException {
        WorldsConfig config = config(folder, WorldsConfigUpgradeTest.LIVE);

        assertTrue(config.hasRandomRecipes("mars"));
        assertFalse(config.hasRandomRecipes("moon"));
        assertEquals(7, config.getWorlds().size());
        assertEquals(1234L, config.getWorld("mars").getRecipeSeed());
        assertEquals(World.Environment.THE_END, config.getWorld("end").getEnvironment());

        JsonObject file = writtenTree(folder);
        assertEquals(1, file.get("configVersion").getAsInt());
        assertEquals(WorldsConfigUpgradeTest.names("mars"), file.get("randomRecipes"));
        assertFalse(written(folder).contains("\"randomRecipes\": false"), written(folder));
        assertTrue(new WorldsConfig(LOGGER, folder, WorldTypes.bundled()).hasRandomRecipes("mars"));
    }

    @Test
    void emptyFileGetsTheNewLayout(@TempDir Path folder) throws IOException {
        WorldsConfig config = config(folder, "{\"worlds\": {}, \"worldGroups\": {}}");

        assertTrue(config.getWorlds().isEmpty());
        JsonObject file = writtenTree(folder);
        assertEquals(1, file.get("configVersion").getAsInt());
        assertTrue(file.getAsJsonArray("randomRecipes").isEmpty());
    }

    @Test
    void newFileGetsTheNewLayout(@TempDir Path folder) throws IOException {
        new WorldsConfig(LOGGER, folder, WorldTypes.bundled());

        assertEquals(1, writtenTree(folder).get("configVersion").getAsInt());
    }

    @Test
    void upgradedFileKeepsItsValuesAndUnknownNamesAreLoggedOnce(@TempDir Path folder) throws IOException {
        String json = "{\"configVersion\": 1, \"worlds\": {\"chaos\": {\"environment\": \"NORMAL\"},"
                + " \"calm\": {\"environment\": \"NORMAL\", \"randomRecipes\": true}},"
                + " \"randomRecipes\": [\"chaos\", \"gone\"], \"worldGroups\": {\"chaos\": [\"chaos\"]}}";
        List<String> warnings = new ArrayList<>();
        Logger logger = Logger.getLogger(WorldsConfigTest.class.getName() + ".unknown");
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord logRecord) {
                warnings.add(logRecord.getMessage());
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        });
        Files.writeString(folder.resolve(WorldsConfig.FILE_NAME), json, StandardCharsets.UTF_8);

        WorldsConfig config = new WorldsConfig(logger, folder, WorldTypes.bundled());

        assertTrue(config.hasRandomRecipes("chaos"));
        assertFalse(config.hasRandomRecipes("calm"), "the old switch counts no more");
        assertFalse(config.hasRandomRecipes("gone"), "not a world");
        assertEquals(
                WorldsConfigUpgradeTest.names("chaos", "gone"),
                writtenTree(folder).get("randomRecipes"));
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.getFirst().contains("gone"), warnings.toString());
    }

    @Test
    void switchingOffOrRemovingTheWorldEmptiesTheList(@TempDir Path folder) throws IOException {
        WorldsConfig config = config(
                folder,
                "{\"configVersion\": 1, \"worlds\": {\"a\": {\"environment\": \"NORMAL\"},"
                        + " \"b\": {\"environment\": \"NORMAL\"}}, \"randomRecipes\": [\"a\", \"b\"]}");

        assertTrue(config.setRandomRecipes("a", true, null));
        assertEquals(
                WorldsConfigUpgradeTest.names("a", "b"), writtenTree(folder).get("randomRecipes"));
        assertTrue(config.setRandomRecipes("a", false, null));
        config.removeWorld("b");

        assertTrue(writtenTree(folder).getAsJsonArray("randomRecipes").isEmpty(), written(folder));
    }
}
