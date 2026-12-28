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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

/** The help topics of the core, which CyberEnte shows. */
class HelpTest {

    private static final List<JsonObject> TOPICS = JsonFiles.resource(
                    CyberEnteCore.class, "help.json", Logger.getLogger(HelpTest.class.getName()))
            .orElseThrow()
            .getAsJsonArray("topics")
            .asList()
            .stream()
            .map(JsonElement::getAsJsonObject)
            .toList();

    /** CyberEnte switches the topics by these names. */
    @Test
    void theNamesStay() {
        assertEquals(
                List.of("settings", "money", "server", "party", "friends", "npc", "whitelist", "update"),
                TOPICS.stream().map(topic -> topic.get("name").getAsString()).toList());
    }

    @Test
    void linesAreValidMiniMessage() {
        MiniMessage strict = MiniMessage.builder().strict(true).build();
        for (JsonObject topic : TOPICS) {
            assertFalse(topic.getAsJsonArray("lines").isEmpty());
            for (JsonElement line : topic.getAsJsonArray("lines")) {
                String text =
                        line instanceof JsonObject object ? object.get("text").getAsString() : line.getAsString();
                assertDoesNotThrow(() -> strict.deserialize(text), text);
            }
        }
    }

    @Test
    void docsDescribeEveryTopic() throws IOException {
        String docs = Files.readString(Path.of("docs/help.md"));
        for (JsonObject topic : TOPICS) {
            String name = topic.get("name").getAsString();
            assertTrue(docs.contains("/cyberente help " + name), name);
        }
    }
}
