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
package de.datenente.cyberente.names;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class NameStyleTest {

    private static final String NAME = "Lea_42";

    private static Optional<NameProblem> problem(String tags) {
        return new NameStyle(tags).problem(NAME);
    }

    private static void hasNoEvents(Component text) {
        assertNull(text.clickEvent());
        assertNull(text.hoverEvent());
        assertNull(text.insertion());
        assertNull(text.font());
        text.children().forEach(NameStyleTest::hasNoEvents);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "<red>",
                "<#ffaa00>",
                "<color:#ffaa00><italic>",
                "<gradient:#00e5ff:#69f0ae><bold>",
                "<rainbow>",
                "<rainbow:!2><underlined>",
                "<transition:#ff0000:#ffff00:0.5>",
                "<b><i><u>",
                "<bold>",
                "<red></red>"
            })
    void takesColorsAndDecorations(String tags) {
        assertEquals(Optional.empty(), problem(tags));
        Component styled = new NameStyle(tags).on(NAME);
        assertEquals(NAME, PlainTextComponentSerializer.plainText().serialize(styled));
        hasNoEvents(styled);
    }

    @ParameterizedTest
    @EnumSource(NamePreset.class)
    void readyStylesAreAllowed(NamePreset preset) {
        assertEquals(Optional.empty(), preset.getStyle().problem(NAME));
        assertTrue(preset.getStyle().teamColor(NAME).isPresent());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Admin",
                "<red>Admin",
                "<red> ",
                "<red>[Owner] <gold>",
                "<name>",
                "<red",
                "\\",
                "<click:run_command:'/op Lea'>",
                "<hover:show_text:'x'>",
                "<insert:x>",
                "<font:minecraft:alt>",
                "<obfuscated>",
                "<obf>",
                "<strikethrough>",
                "<newline>",
                "<br>",
                "<selector:@a>",
                "<lang:block.minecraft.stone>",
                "<key:key.jump>",
                "<score:Lea:kills>",
                "<nbt:entity:'@s':x>",
                "<sprite:items:item/diamond>",
                "<head:Notch>",
                "<shadow:#ff0000>",
                "<pride>",
                "<reset>",
                "&c",
                "<gradient:foo>",
                "<red>\u00A7lx",
                "\u00A7c"
            })
    void refusesEverythingElse(String tags) {
        assertEquals(Optional.of(NameProblem.WRONG), problem(tags));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "<black>",
                "<dark_blue>",
                "<#101010>",
                "<#12>",
                "<#200000>",
                "<gradient:#ffffff:#000000>",
                "<gradient:#000000:#ffffff>",
                "<transition:#000000:#111111:0>"
            })
    void refusesDarkColors(String tags) {
        assertEquals(Optional.of(NameProblem.TOO_DARK), problem(tags));
    }

    @Test
    void refusesLongStyles() {
        String tags = "<bold>".repeat(NameStyle.MAX_LENGTH / "<bold>".length());
        assertEquals(Optional.empty(), problem(tags));
        assertEquals(Optional.of(NameProblem.TOO_LONG), problem(tags + "<b>"));
    }

    @Test
    void theNameIsNeverParsed() {
        Component styled = new NameStyle("<red>").on("<green>x");
        assertEquals("<green>x", PlainTextComponentSerializer.plainText().serialize(styled));
    }

    @Test
    void findsTheNextTeamColor() {
        assertEquals(Optional.of(NamedTextColor.RED), new NameStyle("<red>").teamColor(NAME));
        assertEquals(Optional.of(NamedTextColor.RED), new NameStyle("<#fe5654><bold>").teamColor(NAME));
        assertFalse(new NameStyle("<bold>").teamColor(NAME).isPresent());
    }
}
