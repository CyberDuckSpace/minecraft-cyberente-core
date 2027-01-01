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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MessagesTest {

    static final Logger LOGGER = Logger.getLogger(MessagesTest.class.getName());
    /** String literals that look like message keys. */
    static final Pattern KEY_LITERAL = Pattern.compile("\"([a-z][a-z0-9-]*(?:\\.[a-z0-9-]+)+)\"");
    /** Keys that are built in code ({@code "gamemode.name." + mode}). */
    /** Look like keys but are something else: a setting of spigot.yml. */
    static final Set<String> NO_KEYS = Set.of("commands.send-namespaced");

    static final List<String> DYNAMIC_PREFIXES = List.of();
    /** Only said by the plugins that build on the core. */
    static final Set<String> FOR_OTHERS =
            Set.of("common.no-permission", "common.on", "common.off", "features.group.travel");

    static boolean isKeyLiteral(String literal) {
        if (literal.startsWith("cyberente.")) return false;
        return !literal.endsWith(".json")
                && !literal.endsWith(".dat")
                && !literal.endsWith(".mcmeta")
                && !literal.endsWith(".yml")
                && !literal.endsWith(".properties")
                && !literal.endsWith(".secrets");
    }

    static boolean isDynamic(String key) {
        for (String prefix : DYNAMIC_PREFIXES) {
            if (key.startsWith(prefix)) return true;
        }
        return false;
    }

    static Set<String> keysInCode() throws IOException {
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : (Iterable<Path>) files::iterator) {
                if (!file.toString().endsWith(".java")) continue;
                Matcher matcher = KEY_LITERAL.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    if (isKeyLiteral(matcher.group(1))) keys.add(matcher.group(1));
                }
            }
        }
        return keys;
    }

    @Test
    void everyKeyInCodeExistsAndEveryKeyIsUsed() throws IOException {
        Messages messages = Messages.bundled(LOGGER);
        Set<String> inCode = keysInCode();
        List<String> missing = new ArrayList<>();
        for (String key : inCode) {
            if (!messages.keys().contains(key) && !NO_KEYS.contains(key)) missing.add(key);
        }
        assertTrue(missing.isEmpty(), () -> "Fehlen in messages.json: " + missing);
        List<String> unused = new ArrayList<>();
        for (String key : messages.keys()) {
            if (!inCode.contains(key) && !isDynamic(key) && !FOR_OTHERS.contains(key)) unused.add(key);
        }
        assertTrue(unused.isEmpty(), () -> "Nicht benutzt (entfernen): " + unused);
    }

    @Test
    void textsAreValidMiniMessage() {
        Messages messages = Messages.bundled(LOGGER);
        MiniMessage strict = MiniMessage.builder().strict(true).build();
        for (String key : messages.keys()) {
            // Command usages are plain text, shown as placeholder values
            if (key.startsWith("command.") && key.endsWith(".usage")) continue;
            for (String line : messages.rawLines(key)) {
                String text = line.replaceAll("\\{\\d}", "x").replaceAll("%[a-z]+%", "x");
                assertDoesNotThrow(() -> strict.deserialize(text), key);
            }
        }
    }

    @Test
    void placeholdersStayText() {
        Messages messages = Messages.bundled(LOGGER);
        Component component = messages.text("stats.never-joined", "<red>Haus</red>");
        String text = PlainTextComponentSerializer.plainText().serialize(component);
        assertEquals("<red>Haus</red> war noch nie auf dem Server.", text);
    }

    @Test
    void customFileOverridesAndGetsMissingKeys(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("messages.json");
        String json = "{\"stats.never-joined\": \"Gemerkt: {0}\", \"gibt.es.nicht\": \"x\"}";
        Files.writeString(file, json, StandardCharsets.UTF_8);
        Messages messages = new Messages(LOGGER, folder);
        messages.load();
        assertEquals("Gemerkt: {0}", messages.raw("stats.never-joined"));
        assertEquals(Messages.bundled(LOGGER).raw("common.usage"), messages.raw("common.usage"));
        String written = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(written.contains("\"common.usage\""));
        assertTrue(written.contains("Gemerkt"));
        assertTrue(!written.contains("gibt.es.nicht"));
    }

    /** The file of a server has all texts, also those nobody changed. */
    @Test
    void oldDefaultsWithTheirTopicBecomeTheNewOnes(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("messages.json");
        String topic = "<gradient:#ffb300:#ffe57f><bold>Bank</bold></gradient> <dark_gray>\u00BB</dark_gray> ";
        String now = Messages.bundled(LOGGER).raw("bank.off");
        String json = "{\"bank.off\": \"" + topic + now + "\", \"bank.full\": \"" + topic + "Eigener Text\"}";
        Files.writeString(file, json, StandardCharsets.UTF_8);
        Messages messages = new Messages(LOGGER, folder);
        messages.load();
        assertEquals(now, messages.raw("bank.off"));
        assertEquals(topic + "Eigener Text", messages.raw("bank.full"), "somebody wrote this");
        assertTrue(!Files.readString(file, StandardCharsets.UTF_8).contains(topic + now), "the file is up to date");
    }

    @Test
    void theBenchGetsItsNewNameButOwnTextsStay(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("messages.json");
        Files.writeString(file, "{\"money.history.suit-bench\": \"Anzugbank\"}", StandardCharsets.UTF_8);
        Messages messages = new Messages(LOGGER, folder);
        messages.load();
        assertEquals("Upgrade-Bank", messages.raw("money.history.suit-bench"));
        assertTrue(!Files.readString(file, StandardCharsets.UTF_8).contains("Anzugbank"), "the file is up to date");

        Files.writeString(file, "{\"money.history.suit-bench\": \"Meine Anzugbank\"}", StandardCharsets.UTF_8);
        messages.load();
        assertEquals("Meine Anzugbank", messages.raw("money.history.suit-bench"), "somebody wrote this");
    }

    /** Another plugin has its own class loader, like on the server. */
    @Test
    void readsTheTextsOfAnotherPlugin(@TempDir Path jar, @TempDir Path folder) throws Exception {
        String classFile = OtherPlugin.class.getName().replace('.', '/') + ".class";
        Path copy = jar.resolve(classFile);
        Files.createDirectories(copy.getParent());
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(classFile)) {
            Files.write(copy, in.readAllBytes());
        }
        Path texts = jar.resolve("storage/messages.json");
        Files.createDirectories(texts.getParent());
        Files.writeString(texts, "{\"greeting\": \"Hallo {0}\"}");

        try (URLClassLoader loader = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            Class<?> owner = loader.loadClass(OtherPlugin.class.getName());
            Messages messages = new Messages(owner, LOGGER, folder);
            messages.load();

            assertEquals(List.of("greeting"), messages.keys());
            assertEquals("Hallo {0}", messages.raw("greeting"));
            assertTrue(Files.readString(folder.resolve("messages.json")).contains("greeting"));
        }
    }

    static final class OtherPlugin {}

    @Test
    void takesMissingTextsFromTheCore() {
        Messages core = Messages.bundled(LOGGER);
        Messages plugin = new Messages(OtherPlugin.class, LOGGER, null, core);
        assertEquals(core.raw("common.usage"), plugin.raw("common.usage"));
        assertTrue(plugin.keys().isEmpty(), "they stay texts of the core");
        assertEquals("gibt.es.nicht", plugin.raw("gibt.es.nicht"));
    }

    @Test
    void missingKeyShowsTheKey() {
        assertEquals("gibt.es.nicht", Messages.bundled(LOGGER).raw("gibt.es.nicht"));
    }

    @Test
    void takesChangedTextsOverOnce(@TempDir Path folder) throws IOException {
        Path old = folder.resolve("messages.json");
        Files.writeString(old, "{\"common.usage\": \"So: {0}\", \"home.saved\": \"x\"}", StandardCharsets.UTF_8);
        Messages messages = new Messages(Messages.class, LOGGER, folder, "core-messages.json");
        messages.takeOver(old);
        messages.load();
        assertEquals("So: {0}", messages.raw("common.usage"));
        assertTrue(!messages.keys().contains("home.saved"));

        Files.writeString(old, "{\"common.usage\": \"Anders\"}", StandardCharsets.UTF_8);
        messages.takeOver(old);
        messages.load();
        assertEquals("So: {0}", messages.raw("common.usage"));
    }
}
