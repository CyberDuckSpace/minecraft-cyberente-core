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

import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Chat between servers: only text, colors and decorations. Clicks, hovers and everything the client looks up itself are
 * left out, both when sending and when receiving.
 */
final class SafeText {

    /** Chat of a server without a chat plugin: name and message as arguments. */
    private static final String VANILLA_CHAT = "chat" + ".type.text";

    /** A chat message has at most 256 characters, the rest is room for colors. */
    private static final int MAX_JSON_LENGTH = 16_384;

    private SafeText() {}

    static Component clean(Component component) {
        List<Component> children = new ArrayList<>(component.children().size());
        for (Component child : component.children()) children.add(clean(child));
        return own(component).style(style(component.style())).append(children);
    }

    /** The component without its style and children. */
    private static Component own(Component component) {
        if (component instanceof TextComponent text) return Component.text(text.content());
        if (component instanceof TranslatableComponent chat
                && chat.key().equals(VANILLA_CHAT)
                && chat.arguments().size() == 2) {
            List<TranslationArgument> arguments = chat.arguments();
            return Component.textOfChildren(
                    Component.text("<"),
                    clean(arguments.get(0).asComponent()),
                    Component.text("> "),
                    clean(arguments.get(1).asComponent()));
        }
        return Component.text(PlainTextComponentSerializer.plainText().serialize(component.children(List.of())));
    }

    private static Style style(Style style) {
        return Style.style()
                .color(style.color())
                .decorations(style.decorations())
                .build();
    }

    static String toJson(Component component) {
        String json = GsonComponentSerializer.gson().serialize(clean(component));
        if (json.length() <= MAX_JSON_LENGTH) return json;
        String plain = PlainTextComponentSerializer.plainText().serialize(component);
        return GsonComponentSerializer.gson()
                .serialize(Component.text(plain.substring(0, Math.min(plain.length(), MAX_JSON_LENGTH / 8))));
    }

    /** Empty if it is no component. */
    static Optional<Component> fromJson(String json) {
        try {
            // Null for an empty text
            return Optional.ofNullable(GsonComponentSerializer.gson().deserializeOrNull(json))
                    .map(SafeText::clean);
        } catch (JsonParseException ex) {
            return Optional.empty();
        }
    }
}
