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
package de.datenente.cyberente.menu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * What the mod says about a menu. Nothing in it is trusted.
 *
 * @param menu the number of the menu it is about
 * @param button only for a click: the number of the button
 * @param values only for a click: texts and finite numbers by the key of their input
 */
record ModAnswer(int menu, Kind kind, int button, Map<String, Object> values) {

    /** Far more than all texts of a menu together. */
    static final int MAX_BYTES = 16 * 1024;

    enum Kind {
        CLICK,
        /** The player closed the window. */
        CLOSED,
        /** The mod cannot show this menu. */
        FAILED
    }

    /** Empty for anything that is not such a message. */
    static Optional<ModAnswer> read(byte[] message) {
        if (message.length > MAX_BYTES) return Optional.empty();
        try {
            JsonObject json = JsonParser.parseString(new String(message, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            Kind kind = Kind.valueOf(json.get("type").getAsString().toUpperCase(Locale.ROOT));
            int menu = json.get("menu").getAsInt();
            if (kind != Kind.CLICK) return Optional.of(new ModAnswer(menu, kind, -1, Map.of()));
            return Optional.of(new ModAnswer(menu, kind, json.get("button").getAsInt(), values(json)));
        } catch (JsonParseException
                | IllegalStateException
                | IllegalArgumentException
                | NullPointerException
                | ClassCastException
                | UnsupportedOperationException wrong) {
            // Fields that are missing or of another kind: not from our mod, there is nobody to tell
            return Optional.empty();
        }
    }

    private static Map<String, Object> values(JsonObject json) {
        Map<String, Object> values = new HashMap<>();
        if (!json.has("values")) return values;
        for (Map.Entry<String, JsonElement> value :
                json.getAsJsonObject("values").entrySet()) {
            values.put(value.getKey(), value(value.getValue().getAsJsonPrimitive()));
        }
        return values;
    }

    private static Object value(JsonPrimitive value) {
        if (value.isString()) return value.getAsString();
        double number = value.getAsDouble();
        if (!Double.isFinite(number)) throw new IllegalArgumentException("Not a number");
        return number;
    }
}
