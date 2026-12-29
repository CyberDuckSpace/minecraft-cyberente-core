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
package de.datenente.cyberente.utils.configuration;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Logger;
import org.jetbrains.annotations.Nullable;

/**
 * A part of a file with the same part of its template. One rule for all files: what is missing is as in the template,
 * without a word; what is wrong too, and the log says where (never the value). Without a template a wrong value is a
 * {@link JsonParseException}, so {@link #list} leaves out the entry it is in.
 */
public final class JsonPart {

    /** For the log: file and place, for example {@code auction.json: offers}. */
    private final String place;

    private final Logger logger;
    private final JsonObject json;
    private final @Nullable JsonObject template;

    JsonPart(String file, Logger logger, JsonObject json, @Nullable JsonObject template) {
        this.place = file;
        this.logger = logger;
        this.json = json;
        this.template = template;
    }

    // region Values
    /** Both limits are allowed. */
    public int number(String key, int min, int max) {
        return (int) number(key, (long) min, (long) max);
    }

    public long number(String key, long min, long max) {
        return value(key, "has to be a whole number from " + min + " to " + max, element -> {
            if (!(element instanceof JsonPrimitive primitive)) return null;
            try {
                long number = primitive.getAsBigDecimal().longValueExact();
                return number >= min && number <= max ? number : null;
            } catch (NumberFormatException ex) {
                return null;
            } catch (ArithmeticException ex) {
                // A fraction or too long
                return null;
            }
        });
    }

    public double decimal(String key, double min, double max) {
        return value(key, "has to be a number from " + min + " to " + max, element -> {
            if (!(element instanceof JsonPrimitive primitive) || !primitive.isNumber()) return null;
            double number = primitive.getAsDouble();
            return number >= min && number <= max ? number : null;
        });
    }

    public boolean flag(String key) {
        return value(
                key,
                "has to be true or false",
                element -> element instanceof JsonPrimitive primitive && primitive.isBoolean()
                        ? primitive.getAsBoolean()
                        : null);
    }

    /** @param problem what the log says about a text that is not {@code valid}, for example "is no item" */
    public String text(String key, Predicate<String> valid, String problem) {
        return value(key, problem, element -> {
            if (!(element instanceof JsonPrimitive primitive) || !primitive.isString()) return null;
            String text = primitive.getAsString();
            return valid.test(text) ? text : null;
        });
    }

    /** Whether the file has it, for a key that may be left out. */
    public boolean has(String key) {
        return this.json.has(key) && !this.json.get(key).isJsonNull();
    }

    /** @param read null for a wrong value */
    private <T> T value(String key, String problem, Function<JsonElement, @Nullable T> read) {
        if (has(key)) {
            T value = read.apply(this.json.get(key));
            if (value != null) return value;
            if (this.template == null) throw new JsonParseException("\"" + key + "\" " + problem);
            warn(key, problem + ", the usual value is used");
        }
        JsonElement usual = this.template == null ? null : this.template.get(key);
        if (usual == null) throw new JsonParseException("\"" + key + "\" is missing");
        T value = read.apply(usual);
        if (value == null) throw new IllegalStateException("The template of " + this.place + " is wrong: " + key);
        return value;
    }
    // endregion

    // region Parts
    /** An object in this one. */
    public JsonPart part(String key) {
        JsonObject usual = this.template != null && this.template.get(key) instanceof JsonObject object ? object : null;
        if (this.json.get(key) instanceof JsonObject own) return inside(key, own, usual);
        if (usual == null) throw new JsonParseException("\"" + key + "\" is missing");
        if (has(key)) warn(key, "has to be an object, the usual values are used");
        return inside(key, usual, usual);
    }

    private JsonPart inside(String key, JsonObject own, @Nullable JsonObject usual) {
        return new JsonPart(this.place + ": " + key, this.logger, own, usual);
    }

    /**
     * A list of objects. An entry with a mistake is left out: whatever {@code read} throws as {@link JsonParseException}
     * or {@link IllegalArgumentException} is logged with its number. The others move up, so an entry should not mean
     * something by its place.
     */
    public <T> List<T> list(String key, Function<JsonPart, T> read) {
        return elements(key, (element, number) -> {
            if (!(element instanceof JsonObject object)) throw new JsonParseException("it has to be an object");
            return read.apply(new JsonPart(this.place + ": " + key + " " + number, this.logger, object, null));
        });
    }

    /** The same for a list of whole numbers. */
    public List<Long> numbers(String key, long min, long max) {
        return elements(key, (element, number) -> {
            JsonObject single = new JsonObject();
            single.add(key, element);
            return new JsonPart(this.place, this.logger, single, null).number(key, min, max);
        });
    }

    /** The same for a list of texts. */
    public List<String> texts(String key, Predicate<String> valid, String problem) {
        return elements(key, (element, number) -> {
            JsonObject single = new JsonObject();
            single.add(key, element);
            return new JsonPart(this.place, this.logger, single, null).text(key, valid, problem);
        });
    }

    @FunctionalInterface
    private interface Read<T> {
        /** @param number of the entry, from 1 */
        T entry(JsonElement element, int number);
    }

    private <T> List<T> elements(String key, Read<T> read) {
        List<T> entries = new ArrayList<>();
        int number = 0;
        for (JsonElement element : array(key)) {
            number++;
            try {
                entries.add(read.entry(element, number));
            } catch (JsonParseException | IllegalArgumentException ex) {
                warn(key, "entry " + number + " is left out: " + ex.getMessage());
            }
        }
        return List.copyOf(entries);
    }

    private JsonArray array(String key) {
        if (this.json.get(key) instanceof JsonArray own) return own;
        if (this.template == null || !(this.template.get(key) instanceof JsonArray usual)) {
            throw new JsonParseException("the list \"" + key + "\" is missing");
        }
        if (has(key)) warn(key, "has to be a list, the usual one is used");
        return usual;
    }
    // endregion

    /** The whole part, for what the methods here do not know. */
    public JsonObject json() {
        return this.json;
    }

    private void warn(String key, String problem) {
        this.logger.warning(this.place + ": \"" + key + "\" " + problem);
    }
}
