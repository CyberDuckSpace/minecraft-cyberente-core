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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MovedTextsTest {

    private static final Logger LOGGER = Logger.getLogger(MovedTextsTest.class.getName());

    @Test
    void changedTextsGoToCyberEnteAndItsOwnWin(@TempDir Path plugins) throws IOException {
        Path core = Files.createDirectory(plugins.resolve("CyberEnte-Core"));
        Path cyberEnte = plugins.resolve("CyberEnte");
        MovedTexts.toCyberEnte(core, cyberEnte, LOGGER);
        assertFalse(Files.exists(cyberEnte), "nothing to move");

        Files.createDirectory(cyberEnte);
        Files.writeString(
                core.resolve("messages.json"),
                "{\"friend.menu.title\": \"Kumpel\", \"travel.blindness\": \"Dunkel\", \"common.usage\": \"So: {0}\"}");
        Path target = cyberEnte.resolve("messages.json");
        Files.writeString(target, "{\"travel.blindness\": \"Finster\"}");
        MovedTexts.toCyberEnte(core, cyberEnte, LOGGER);
        String texts = Files.readString(target);
        assertTrue(texts.contains("Kumpel") && texts.contains("Finster"), texts);
        assertFalse(texts.contains("Dunkel") || texts.contains("common.usage"), texts);
    }
}
