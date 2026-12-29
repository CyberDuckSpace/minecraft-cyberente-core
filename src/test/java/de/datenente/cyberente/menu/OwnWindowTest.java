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

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class OwnWindowTest {

    private static final Component TITLE =
            Component.text("Lager: ").append(Component.text("Mond", NamedTextColor.AQUA));

    @Test
    void theModFindsTheMark() {
        assertEquals(
                "cyberente:window/1",
                GsonComponentSerializer.gson()
                        .serializeToTree(OwnWindow.marked(TITLE))
                        .getAsJsonObject()
                        .get("insertion")
                        .getAsString());
    }

    /** Geyser sends Bedrock the title as legacy text. */
    @Test
    void nobodyElseSeesIt() {
        Component marked = OwnWindow.marked(TITLE);
        PlainTextComponentSerializer plain = PlainTextComponentSerializer.plainText();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();
        assertEquals(plain.serialize(TITLE), plain.serialize(marked));
        assertEquals(legacy.serialize(TITLE), legacy.serialize(marked));
    }
}
