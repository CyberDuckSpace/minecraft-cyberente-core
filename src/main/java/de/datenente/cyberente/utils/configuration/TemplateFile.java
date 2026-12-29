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

import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiPredicate;
import java.util.logging.Logger;

/**
 * A file with a long list, like the prices of a shop, whose template is in {@code storage/} of the jar. Single settings
 * belong into {@code config.json}.
 *
 * <pre>{@code
 * JsonPart file = new TemplateFile(AuctionConfig.class, "auction.json", logger).load(dataFolder);
 * int hours = file.part("offers").number("hours", 1, MAX_HOURS);
 * List<Price> prices = file.list("prices", part -> new Price(part.number("coins", 1, MAX)));
 * }</pre>
 *
 * <p>The rule for mistakes, see {@link JsonPart}: a wrong value counts as the one of the template, a wrong entry of a list
 * is left out, and the log names the file and the place. The file of the admin is never overwritten because of them.
 */
public final class TemplateFile {

    private final Class<?> owner;
    private final String name;
    private final Logger logger;

    /**
     * @param owner a class of the plugin, its jar has the template
     * @param name of the file and of the template
     */
    public TemplateFile(Class<?> owner, String name, Logger logger) {
        this.owner = owner;
        this.name = name;
        this.logger = logger;
    }

    /** Writes the template if there is no file yet. A file that cannot be read stays, and the template counts. */
    public JsonPart load(Path folder) {
        return load(folder, (own, template) -> false);
    }

    /**
     * @param update brings an existing file up to date, for example with entries that are new in the template; gets the
     *     file and the template and returns whether it changed the file, which is written then
     */
    public JsonPart load(Path folder, BiPredicate<JsonObject, JsonObject> update) {
        JsonObject template = template();
        Path file = folder.resolve(this.name);
        if (Files.notExists(file)) {
            JsonFiles.write(file, template, this.logger);
            return read(template);
        }
        JsonObject own = JsonFiles.file(file, this.logger).orElse(template);
        if (own != template && update.test(own, template)) JsonFiles.write(file, own, this.logger);
        return read(own);
    }

    /** Without a file, for tests. */
    public JsonPart read(JsonObject json) {
        return new JsonPart(this.name, this.logger, json, template());
    }

    private JsonObject template() {
        return JsonFiles.resource(this.owner, this.name, this.logger)
                .orElseThrow(() -> new IllegalStateException(this.name + " is missing in the jar"));
    }
}
