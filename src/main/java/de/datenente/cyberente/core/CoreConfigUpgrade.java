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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;

/**
 * Turns {@code config.json} of version 1 into version 2 (ADR-074): switches without values are plain booleans, everything
 * about this server is in {@code network.server}, and {@code whitelist.shared} becomes a group in {@code sync}.
 */
final class CoreConfigUpgrade {

    static final String BANK = "bank";
    static final String WHITELIST = "whitelist";

    /** Switches that only had {@code enabled}. */
    private static final List<String> PLAIN_SWITCHES = List.of("party", "names", "npc", "coins", "bedrockForms");

    /** Old key in {@code network} → new key in {@code network.server.features}. */
    private static final List<Map.Entry<String, String>> FEATURES = List.of(
            Map.entry("chat", "sharedChat"),
            Map.entry("playerList", "sharedPlayers"),
            Map.entry("joinMessages", "sharedJoins"),
            Map.entry("switching", "switching"),
            Map.entry("switchEffect", "switchEffect"));

    private CoreConfigUpgrade() {}

    /** @return whether the tree was changed */
    static boolean toVersionTwo(JsonObject config) {
        if (version(config) >= 2) return false;
        for (String key : PLAIN_SWITCHES) {
            JsonElement value = config.get(key);
            if (value != null && value.isJsonObject()) config.addProperty(key, enabled(value.getAsJsonObject()));
        }
        boolean sharedWhitelist = true;
        if (config.get(WHITELIST) instanceof JsonObject whitelist) {
            if (whitelist.has("shared"))
                sharedWhitelist = whitelist.get("shared").getAsBoolean();
            whitelist.remove("shared");
        }
        JsonObject network = config.get("network") instanceof JsonObject old ? old : new JsonObject();
        config.add("network", network(network, sharedWhitelist));
        return true;
    }

    private static JsonObject network(JsonObject old, boolean sharedWhitelist) {
        JsonObject network = new JsonObject();
        copy(old, "enabled", network, "enabled");
        copy(old, "database", network, "database");
        JsonObject server = new JsonObject();
        if (old.get("server") instanceof JsonElement name && name.isJsonPrimitive()) server.add("name", name);
        server.add("java", address(old, "host", "port"));
        server.add("bedrock", address(old, "bedrockHost", "bedrockPort"));
        JsonObject features = new JsonObject();
        for (Map.Entry<String, String> feature : FEATURES) copy(old, feature.getKey(), features, feature.getValue());
        server.add("features", features);
        server.add("sync", defaultSync(sharedWhitelist));
        network.add("server", server);
        network.add("servers", new JsonArray());
        return network;
    }

    /** What a new server shares: the bank, and the whitelist unless it had its own. */
    static JsonObject defaultSync(boolean sharedWhitelist) {
        JsonObject sync = new JsonObject();
        sync.add(BANK, list(BANK));
        if (sharedWhitelist) sync.add(WHITELIST, list(WHITELIST));
        return sync;
    }

    private static JsonObject address(JsonObject old, String host, String port) {
        JsonObject address = new JsonObject();
        copy(old, host, address, "host");
        copy(old, port, address, "port");
        return address;
    }

    private static JsonArray list(String value) {
        JsonArray list = new JsonArray();
        list.add(value);
        return list;
    }

    private static void copy(JsonObject from, String key, JsonObject to, String newKey) {
        if (from.has(key)) to.add(newKey, from.get(key));
    }

    private static boolean enabled(JsonObject section) {
        JsonElement enabled = section.get("enabled");
        return enabled != null && enabled.isJsonPrimitive() && enabled.getAsBoolean();
    }

    private static int version(JsonObject config) {
        JsonElement version = config.get("configVersion");
        return version != null && version.isJsonPrimitive() ? version.getAsInt() : 0;
    }
}
