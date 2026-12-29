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
package de.datenente.cyberente.messages;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * The texts of what moved from the core to CyberEnte: an admin may have changed them. Copies them to the file of CyberEnte
 * before the core drops them from its own; texts that are there already win.
 */
public final class MovedTexts {

    private static final List<String> TO_CYBERENTE = List.of(
            "friend.", "command.friend.", "invsee.", "command.invsee.", "summon.", "command.summon.", "travel.");

    private MovedTexts() {}

    /**
     * Call before the texts of the core are loaded.
     *
     * @param core folder of the core
     * @param cyberEnte folder of CyberEnte
     */
    public static void toCyberEnte(Path core, Path cyberEnte, Logger logger) {
        JsonObject old =
                JsonFiles.file(core.resolve(Messages.FILE_NAME), logger).orElseGet(JsonObject::new);
        old.keySet().removeIf(key -> TO_CYBERENTE.stream().noneMatch(key::startsWith));
        if (old.isEmpty()) return;

        Path target = cyberEnte.resolve(Messages.FILE_NAME);
        JsonObject texts = JsonFiles.file(target, logger).orElseGet(JsonObject::new);
        // Broken: the admin has to repair it
        if (texts.isEmpty() && Files.exists(target)) return;
        int moved = 0;
        for (Map.Entry<String, JsonElement> text : old.entrySet()) {
            if (texts.has(text.getKey())) continue;
            texts.add(text.getKey(), text.getValue());
            moved++;
        }
        if (moved == 0) return;
        JsonFiles.write(target, texts, logger);
        logger.info("Moved " + moved + " texts to " + target);
    }
}
