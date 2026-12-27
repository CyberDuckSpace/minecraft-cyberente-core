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
import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.updater.UpdateTargets;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * CyberEnte installed Space itself up to 3.11.1, unless {@code installSpace} was false in its {@code config.json}. The
 * updater does it now; servers without Space stay without it.
 */
final class SpaceSwitch {

    private static final String OLD_FILE = "config.json";
    private static final String OLD_SWITCH = "installSpace";
    private static final String SWITCH = "installMissing";

    private SpaceSwitch() {}

    /** Before the updater reads its file. CyberEnte drops the old switch from its file later. */
    static void takeOver(CoreFolder folder, Logger logger) {
        JsonElement installs = JsonFiles.file(folder.old().resolve(OLD_FILE), logger)
                .map(config -> config.get(OLD_SWITCH))
                .orElse(null);
        if (installs == null || !installs.isJsonPrimitive() || installs.getAsBoolean()) return;
        Path file = folder.path().resolve(UpdaterConfig.FILE_NAME);
        Optional<JsonObject> updater = JsonFiles.file(file, logger);
        if (updater.isEmpty() || !(updater.get().get("cyberente") instanceof JsonArray entries)) return;
        for (JsonElement element : entries) {
            if (!(element instanceof JsonObject entry) || entry.has(SWITCH) || !entry.has("plugin")) continue;
            if (!UpdateTargets.SPACE_NAME.equalsIgnoreCase(entry.get("plugin").getAsString())) continue;
            entry.addProperty(SWITCH, false);
            JsonFiles.write(file, updater.get(), logger);
        }
    }
}
