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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TemplateFileTest {

    private static final String NAME = "template-test.json";

    @TempDir
    Path folder;

    private final Logger logger = Logger.getAnonymousLogger();
    private final List<String> log = new ArrayList<>();
    private final TemplateFile file = new TemplateFile(TemplateFileTest.class, NAME, this.logger);

    private record Item(String name, long price) {}

    @BeforeEach
    void listen() {
        this.logger.setUseParentHandlers(false);
        this.logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord line) {
                log.add(line.getMessage());
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        });
    }

    private JsonPart load(String content) throws IOException {
        Files.writeString(this.folder.resolve(NAME), content);
        return this.file.load(this.folder);
    }

    private static List<Item> items(JsonPart part) {
        return part.list(
                "items",
                entry -> new Item(
                        entry.text("item", text -> text.matches("[a-z]+"), "is no item"),
                        entry.number("price", 1L, 10L)));
    }

    @Test
    void aNewFileIsTheTemplate() {
        JsonPart part = this.file.load(this.folder);
        assertTrue(Files.exists(this.folder.resolve(NAME)));
        assertEquals(48, part.part("offers").number("hours", 1, 100));
        assertEquals(List.of(new Item("stone", 5)), items(part));
        assertTrue(this.log.isEmpty());
    }

    @Test
    void whatIsMissingIsAsInTheTemplateWithoutAWord() throws IOException {
        JsonPart part = load("{\"offers\": {\"hours\": 5}}");
        assertEquals(5, part.part("offers").number("hours", 1, 100));
        assertEquals(2.5, part.part("offers").decimal("fee", 0, 50));
        assertEquals(List.of(100L, 200L), part.numbers("prices", 1, 1000));
        assertTrue(this.log.isEmpty(), this.log.toString());
    }

    @Test
    void whatIsWrongIsAsInTheTemplateAndTheLogSaysWhere() throws IOException {
        JsonPart part = load("{\"offers\": {\"hours\": 1.5, \"fee\": \"secret\", \"open\": \"yes\"}, \"items\": 3}");
        JsonPart offers = part.part("offers");
        assertEquals(48, offers.number("hours", 1, 100));
        assertEquals(2.5, offers.decimal("fee", 0, 50));
        assertTrue(offers.flag("open"));
        assertEquals(1, items(part).size());
        assertEquals(4, this.log.size(), this.log.toString());
        assertTrue(this.log.getFirst().startsWith(NAME + ": offers: \"hours\" "), this.log.getFirst());
        assertFalse(this.log.toString().contains("secret"), "never the value");
    }

    @Test
    void aWrongEntryIsLeftOut() throws IOException {
        JsonPart part = load("{\"items\": [{\"item\": \"dirt\", \"price\": 1}, {\"item\": \"dirt\"}, 5,"
                + " {\"item\": \"B4\", \"price\": 1}, {\"item\": \"sand\", \"price\": 11}, {\"item\": \"clay\", \"price\": 2}],"
                + " \"prices\": [1, \"x\", 3]}");
        assertEquals(List.of(new Item("dirt", 1), new Item("clay", 2)), items(part));
        assertEquals(4, this.log.size(), this.log.toString());
        assertTrue(this.log.getFirst().contains("entry 2"), this.log.getFirst());
        assertEquals(List.of(1L, 3L), part.numbers("prices", 1, 10));
    }

    @Test
    void aBrokenFileStays() throws IOException {
        JsonPart part = load("{ broken");
        assertEquals(48, part.part("offers").number("hours", 1, 100));
        assertEquals("{ broken", Files.readString(this.folder.resolve(NAME)));
    }

    @Test
    void anUpdateIsWritten() throws IOException {
        load("{\"prices\": [7]}");
        JsonPart part = this.file.load(this.folder, (own, template) -> {
            own.add("items", template.get("items"));
            return true;
        });
        assertEquals(1, items(part).size());
        assertTrue(Files.readString(this.folder.resolve(NAME)).contains("stone"));
        assertEquals(List.of(7L), part.numbers("prices", 1, 10));
    }

    @Test
    void whatNobodyKnowsIsAMistakeInTheCode() {
        JsonPart part = this.file.load(this.folder);
        assertThrows(JsonParseException.class, () -> part.number("nothing", 1, 2));
        assertThrows(JsonParseException.class, () -> part.part("nothing"));
        assertThrows(IllegalStateException.class, () -> part.part("offers").number("hours", 1, 2));
    }
}
