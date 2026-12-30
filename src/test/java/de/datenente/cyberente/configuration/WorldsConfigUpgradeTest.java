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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WorldsConfigUpgradeTest {

    /** The file of the Space server before version 1, one world switched on. */
    static final String LIVE = "{\"worlds\": {"
            + "\"verdania\": {\"generator\": \"VERDANIA\", \"environment\": \"NORMAL\", \"randomRecipes\": false},"
            + " \"nether\": {\"generator\": \"NETHER\", \"environment\": \"NETHER\", \"randomRecipes\": false},"
            + " \"moon\": {\"generator\": \"MOON\", \"environment\": \"NORMAL\", \"randomRecipes\": false},"
            + " \"lobby\": {\"generator\": \"LOBBY\", \"environment\": \"NORMAL\", \"randomRecipes\": false},"
            + " \"mars\": {\"generator\": \"MARS\", \"environment\": \"NORMAL\", \"randomRecipes\": true,"
            + " \"recipeSeed\": 1234},"
            + " \"earth\": {\"generator\": \"EARTH\", \"environment\": \"NORMAL\", \"randomRecipes\": false},"
            + " \"end\": {\"generator\": \"END\", \"environment\": \"THE_END\", \"randomRecipes\": false}},"
            + " \"worldGroups\": {}}";

    static JsonObject parse(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    static JsonArray names(String... names) {
        JsonArray list = new JsonArray();
        for (String name : names) list.add(name);
        return list;
    }

    @Test
    void liveFileKeepsAllWorldsAndListsTheSwitchedOnes() {
        JsonObject file = parse(LIVE);

        assertTrue(WorldsConfigUpgrade.toVersionOne(file));

        JsonObject worlds = file.getAsJsonObject("worlds");
        assertEquals(7, worlds.size());
        for (Map.Entry<String, ?> world : worlds.entrySet()) {
            JsonObject definition = worlds.getAsJsonObject(world.getKey());
            assertFalse(definition.has("randomRecipes"), world.getKey());
            assertTrue(definition.has("generator"), world.getKey());
            assertTrue(definition.has("environment"), world.getKey());
        }
        assertEquals("MOON", worlds.getAsJsonObject("moon").get("generator").getAsString());
        assertEquals(1234L, worlds.getAsJsonObject("mars").get("recipeSeed").getAsLong());
        assertEquals(names("mars"), file.get("randomRecipes"));
        assertEquals(1, file.get("configVersion").getAsInt());
        assertEquals(new JsonObject(), file.get("worldGroups"));
    }

    @Test
    void emptyFileGetsAnEmptyList() {
        JsonObject file = parse("{\"worlds\": {}, \"worldGroups\": {}}");

        assertTrue(WorldsConfigUpgrade.toVersionOne(file));

        assertEquals(new JsonObject(), file.get("worlds"));
        assertEquals(new JsonArray(), file.get("randomRecipes"));
        assertEquals(1, file.get("configVersion").getAsInt());
    }

    @Test
    void fileWithoutKeysIsUpgraded() {
        JsonObject file = parse("{}");

        assertTrue(WorldsConfigUpgrade.toVersionOne(file));

        assertEquals(new JsonArray(), file.get("randomRecipes"));
        assertEquals(1, file.get("configVersion").getAsInt());
    }

    @Test
    void upgradedFileIsNotTouched() {
        String json = "{\"configVersion\": 1, \"worlds\": {\"chaos\": {\"environment\": \"NORMAL\"}},"
                + " \"randomRecipes\": [\"chaos\", \"gone\"], \"worldGroups\": {\"chaos\": [\"chaos\"]}}";
        JsonObject file = parse(json);

        assertFalse(WorldsConfigUpgrade.toVersionOne(file));

        assertEquals(parse(json), file);
    }

    @Test
    void oddValuesDoNotCountAsSwitchedOn() {
        JsonObject file = parse("{\"worlds\": {\"a\": {\"randomRecipes\": \"yes\"}, \"b\": {\"randomRecipes\": 1},"
                + " \"c\": {\"randomRecipes\": null}, \"d\": {\"randomRecipes\": true}, \"e\": null}}");

        WorldsConfigUpgrade.toVersionOne(file);

        assertEquals(names("d"), file.get("randomRecipes"));
        assertFalse(file.getAsJsonObject("worlds").getAsJsonObject("a").has("randomRecipes"));
        assertTrue(file.getAsJsonObject("worlds").has("e"));
    }
}
