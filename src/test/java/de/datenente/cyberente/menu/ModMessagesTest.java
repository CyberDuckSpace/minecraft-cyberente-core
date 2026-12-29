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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

/** The examples in {@code resources/mod-menu} are the same in the tests of the mod. */
class ModMessagesTest {

    private final ModMessages messages = new ModMessages(icon -> new byte[] {1, 2, 3});

    static byte[] example(String name) throws Exception {
        try (var file = ModMessagesTest.class.getResourceAsStream("/mod-menu/" + name + ".json")) {
            return file.readAllBytes();
        }
    }

    private static JsonElement json(byte[] message) {
        return JsonParser.parseString(new String(message, StandardCharsets.UTF_8));
    }

    private static MenuEntry entry(String label, Material icon) {
        return MenuEntry.of(Component.text(label), icon, player -> {});
    }

    private static MenuEntry withOwnLook(String label) {
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(Material.PAPER);
        when(item.clone()).thenReturn(item);
        return MenuEntry.of(Component.text(label), MenuIcon.of(item), player -> {});
    }

    static ModMenu list() {
        MenuInput.Text field = new MenuInput.Text("search", Component.text("Wonach suchst du?"), "auto", 40);
        return new ModMenu(
                new MenuPage(
                        Menu.Kind.LIST,
                        Component.text("Shop", NamedTextColor.GOLD),
                        List.of(Component.text("Willkommen")),
                        List.of(),
                        List.of(entry("Kaufen", Material.EMERALD).withChosen(true), entry("Verkaufen", Material.PAPER)),
                        List.of(
                                entry("Laterne", Material.LANTERN).withHint(Component.text("5 Coins")),
                                withOwnLook("UFO").withLocked(true)),
                        2,
                        3,
                        entry("Seite 1", Material.PAPER),
                        null,
                        entry("Seite 3", Material.PAPER),
                        MenuEntry.closing(Component.text("Schließen")),
                        2,
                        true),
                new ModMenu.Search(field, entry("Suchen", Material.SPYGLASS)));
    }

    static ModMenu page() {
        List<MenuInput.Option> options = List.of(
                new MenuInput.Option("small", Component.text("Klein")),
                new MenuInput.Option("big", Component.text("Groß")));
        return new ModMenu(
                new MenuPage(
                        Menu.Kind.PAGE,
                        Component.text("Neues Zuhause"),
                        List.of(),
                        List.of(
                                new MenuInput.Text("name", Component.text("Name"), "Basis", 16),
                                new MenuInput.Choice("size", Component.text("Größe"), options, "big"),
                                new MenuInput.Range("amount", Component.text("Anzahl"), 1, 64, 0.5f, 8)),
                        List.of(),
                        List.of(),
                        1,
                        1,
                        null,
                        null,
                        null,
                        entry("Speichern", Material.LIME_DYE),
                        1,
                        false),
                null);
    }

    @Test
    void writesTheExamples() throws Exception {
        assertEquals(json(example("open-list")), json(this.messages.open(7, list())));
        assertEquals(json(example("open-page")), json(this.messages.open(8, page())));
        assertEquals(json(example("close")), json(this.messages.close(7)));
    }

    @Test
    void readsTheExamples() throws Exception {
        assertEquals(
                new ModAnswer(8, ModAnswer.Kind.CLICK, 0, Map.of("name", "Mond \"1\"", "size", "small", "amount", 2.5)),
                ModAnswer.read(example("click")).orElseThrow());
        assertEquals(
                new ModAnswer(7, ModAnswer.Kind.CLOSED, -1, Map.of()),
                ModAnswer.read(example("closed")).orElseThrow());
        assertEquals(
                new ModAnswer(7, ModAnswer.Kind.FAILED, -1, Map.of()),
                ModAnswer.read(example("failed")).orElseThrow());
    }

    @Test
    void anythingElseIsNoAnswer() {
        for (String wrong : List.of(
                "",
                "null",
                "[]",
                "{",
                "7",
                "{\"type\":\"click\",\"menu\":7}",
                "{\"type\":\"click\",\"menu\":7,\"button\":\"x\"}",
                "{\"type\":\"click\",\"menu\":{},\"button\":1}",
                "{\"type\":\"click\",\"menu\":null,\"button\":1}",
                "{\"type\":\"click\",\"menu\":7,\"button\":1,\"values\":[]}",
                "{\"type\":\"click\",\"menu\":7,\"button\":1,\"values\":{\"a\":null}}",
                "{\"type\":\"click\",\"menu\":7,\"button\":1,\"values\":{\"a\":{}}}",
                "{\"type\":\"click\",\"menu\":7,\"button\":1,\"values\":{\"a\":1e999}}",
                "{\"type\":\"open\",\"menu\":7}",
                "{\"menu\":7}",
                "[".repeat(5000))) {
            assertTrue(ModAnswer.read(wrong.getBytes(StandardCharsets.UTF_8)).isEmpty(), wrong);
        }
        byte[] big = ("{\"type\":\"closed\",\"menu\":7" + " ".repeat(ModAnswer.MAX_BYTES) + "}")
                .getBytes(StandardCharsets.UTF_8);
        assertTrue(ModAnswer.read(big).isEmpty());
    }
}
