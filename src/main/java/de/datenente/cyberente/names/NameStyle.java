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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jspecify.annotations.Nullable;

/**
 * How a player's name looks: only MiniMessage tags in front of the name, never the name itself.
 *
 * @param tags e.g. {@code <gradient:#00e5ff:#69f0ae><bold>}
 */
record NameStyle(String tags) {

    static final int MAX_LENGTH = 120;

    /**
     * Relative luminance (WCAG) that can still be read on the dark background of chat and tab list. Pure blue, which every
     * rainbow has, is just above it.
     */
    private static final double MIN_LUMINANCE = 0.06;

    /** Nothing to click, no other font, no unreadable letters and no text of its own. */
    private static final MiniMessage TAGS = MiniMessage.builder()
            .tags(TagResolver.resolver(
                    StandardTags.color(),
                    StandardTags.gradient(),
                    StandardTags.rainbow(),
                    StandardTags.transition(),
                    StandardTags.decorations(TextDecoration.BOLD),
                    StandardTags.decorations(TextDecoration.ITALIC),
                    StandardTags.decorations(TextDecoration.UNDERLINED)))
            .build();

    private static final String NAME = "name";

    /** The name in this style. */
    Component on(String name) {
        return TAGS.deserialize(this.tags + "<" + NAME + ">", Placeholder.unparsed(NAME, name));
    }

    /** What is wrong with this style for this name, or empty. */
    Optional<NameProblem> problem(String name) {
        if (this.tags.length() > MAX_LENGTH) return Optional.of(NameProblem.TOO_LONG);
        Component styled;
        try {
            styled = on(name);
        } catch (ParsingException ex) {
            // Old color codes with a section sign
            return Optional.of(NameProblem.WRONG);
        }
        // Everything that is no known tag stays as text
        if (!PlainTextComponentSerializer.plainText().serialize(styled).equals(name)) {
            return Optional.of(NameProblem.WRONG);
        }
        boolean dark = colors(styled).stream().anyMatch(color -> luminance(color) < MIN_LUMINANCE);
        return dark ? Optional.of(NameProblem.TOO_DARK) : Optional.empty();
    }

    /** The team color closest to the first letter; empty if the style has no color. */
    Optional<NamedTextColor> teamColor(String name) {
        return colors(on(name)).stream().findFirst().map(NamedTextColor::nearestTo);
    }

    /** The colors of all letters in order. */
    private static List<TextColor> colors(Component text) {
        List<TextColor> colors = new ArrayList<>();
        collect(text, null, colors);
        return colors;
    }

    private static void collect(Component text, @Nullable TextColor inherited, List<TextColor> colors) {
        TextColor color = text.color() == null ? inherited : text.color();
        boolean visible = text instanceof TextComponent part && !part.content().isEmpty();
        if (visible && color != null) colors.add(color);
        text.children().forEach(child -> collect(child, color, colors));
    }

    private static double luminance(TextColor color) {
        return 0.2126 * linear(color.red()) + 0.7152 * linear(color.green()) + 0.0722 * linear(color.blue());
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
