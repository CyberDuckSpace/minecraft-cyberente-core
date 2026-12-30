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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Map;

/**
 * Turns {@code worlds.json} without {@code configVersion} into version 1: {@code randomRecipes} is no longer a switch in every
 * world but one list of world names at the top.
 */
final class WorldsConfigUpgrade {

    /** Layout of the file. 0: no {@code configVersion}, a switch per world. 1: one list {@code randomRecipes}. */
    static final int CONFIG_VERSION = 1;

    static final String VERSION = "configVersion";
    static final String WORLDS = "worlds";
    static final String RANDOM_RECIPES = "randomRecipes";

    private WorldsConfigUpgrade() {}

    /** @return whether the tree was changed */
    static boolean toVersionOne(JsonObject file) {
        if (version(file) >= CONFIG_VERSION) return false;
        JsonArray list = file.get(RANDOM_RECIPES) instanceof JsonArray old ? old : new JsonArray();
        if (file.get(WORLDS) instanceof JsonObject worlds) {
            for (Map.Entry<String, JsonElement> world : worlds.entrySet()) {
                if (!(world.getValue() instanceof JsonObject definition)) continue;
                JsonElement flag = definition.remove(RANDOM_RECIPES);
                JsonPrimitive name = new JsonPrimitive(world.getKey());
                if (isTrue(flag) && !list.contains(name)) list.add(name);
            }
        }
        file.add(RANDOM_RECIPES, list);
        file.addProperty(VERSION, CONFIG_VERSION);
        return true;
    }

    private static boolean isTrue(JsonElement flag) {
        return flag instanceof JsonPrimitive primitive && primitive.isBoolean() && primitive.getAsBoolean();
    }

    private static int version(JsonObject file) {
        return file.get(VERSION) instanceof JsonPrimitive version && version.isNumber() ? version.getAsInt() : 0;
    }
}
