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
package de.datenente.cyberente.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class SafeTextTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void onlyColorsAndDecorationsStay() {
        Component evil = MiniMessage.miniMessage()
                .deserialize("<red><b>Hallo</b> <click:run_command:'/op Eve'><hover:show_text:'x'><insert:y>hier"
                        + "</insert></hover></click></red>");
        String json = SafeText.toJson(evil);
        assertFalse(json.contains("op Eve"));
        assertFalse(json.contains("hover"));
        assertFalse(json.contains("insertion"));
        Component received = SafeText.fromJson(json).orElseThrow();
        assertEquals("Hallo hier", plain(received));
        assertTrue(json.contains("red") && json.contains("bold"));
    }

    /** Another server may write what it wants. */
    @Test
    void receivedTextIsCleanedToo() {
        String json = "{\"text\":\"a\",\"click_event\":{\"action\":\"run_command\",\"command\":\"/stop\"},\"extra\":["
                + "{\"selector\":\"@e\"},{\"text\":\"b\",\"insertion\":\"c\"}]}";
        String cleaned =
                GsonComponentSerializer.gson().serialize(SafeText.fromJson(json).orElseThrow());
        assertFalse(cleaned.contains("stop"));
        assertFalse(cleaned.contains("selector"));
        assertFalse(cleaned.contains("insertion"));
        assertTrue(SafeText.fromJson("{broken").isEmpty());
        assertTrue(SafeText.fromJson("[]").isEmpty());
        assertTrue(SafeText.fromJson("").isEmpty());
    }

    @Test
    void vanillaChatKeepsNameAndText() {
        Component chat = Component.translatable(
                "chat.type.text", Component.text("Anna", NamedTextColor.GOLD), Component.text("Hi"));
        assertEquals("<Anna> Hi", plain(SafeText.fromJson(SafeText.toJson(chat)).orElseThrow()));
    }

    @Test
    void hugeTextIsCut() {
        Component huge = Component.text("x".repeat(100_000)).decorate(TextDecoration.BOLD);
        assertTrue(SafeText.toJson(huge).length() < 16_384);
    }
}
