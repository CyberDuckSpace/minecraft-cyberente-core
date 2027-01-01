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

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * The coin behind an amount of money. It is sent together with the name of the currency: as a text only the language file
 * of our resource pack knows, with the coin as its argument and the name as its fallback. So a Java client shows the coin if
 * its pack has one and else the name, and so do the console and the logs.
 *
 * <p>Geyser translates on the server and does not know the text, so Bedrock players always get the name, until
 * {@link BedrockCoins} puts the coin itself in.
 */
public final class CoinSymbol {

    /** In {@code lang/en_us.json} of the pack, where it is nothing but its argument. */
    static final String KEY = "cyberente.coin";

    /** In {@code font/default.json} of the pack, and with the same code in {@code glyph_E2.png} for Bedrock. */
    static final String GLYPH = "\uE201";

    /** Whatever the text around it looks like: another color would tint the picture, bold would draw it twice. */
    private static final Component COIN = Component.text(
            GLYPH,
            Style.style()
                    .font(Style.DEFAULT_FONT)
                    .color(NamedTextColor.WHITE)
                    .shadowColor(ShadowColor.none())
                    .decorations(Set.of(TextDecoration.values()), false)
                    .build());

    private CoinSymbol() {}

    /** @param currency what everybody gets who has no picture of the coin */
    public static Component of(String currency) {
        return Component.translatable(KEY, currency, COIN);
    }

    /** The same text with the coin itself, for somebody who certainly has its picture. */
    static Component drawn(Component text) {
        List<Component> children =
                text.children().stream().map(CoinSymbol::drawn).toList();
        if (!(text instanceof TranslatableComponent translatable)) return text.children(children);
        if (isCoin(text)) {
            return Component.text()
                    .style(text.style())
                    .append(COIN)
                    .append(children)
                    .build();
        }
        List<Component> arguments = translatable.arguments().stream()
                .map(TranslationArgument::asComponent)
                .map(CoinSymbol::drawn)
                .toList();
        return translatable.arguments(arguments).children(children);
    }

    // region Lines
    /** Without any look, for texts that have to be cut into lines; each coin is one letter. */
    public static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(drawn(text));
    }

    /**
     * Puts the coins back in.
     *
     * @param line a part of what {@link #plain} made
     * @param text the whole text, as it was before
     */
    public static Component line(String line, Component text) {
        if (!line.contains(GLYPH)) return Component.text(line);
        Component coin = find(text).orElse(COIN);
        return Component.text(line)
                .replaceText(change -> change.matchLiteral(GLYPH).replacement(coin));
    }

    private static Optional<Component> find(Component text) {
        if (isCoin(text)) return Optional.of(text.children(List.of()));
        Stream<Component> arguments = text instanceof TranslatableComponent translatable
                ? translatable.arguments().stream().map(TranslationArgument::asComponent)
                : Stream.empty();
        return Stream.concat(arguments, text.children().stream())
                .map(part -> find(part).orElse(null))
                .filter(Objects::nonNull)
                .findFirst();
    }
    // endregion

    private static boolean isCoin(Component text) {
        return text instanceof TranslatableComponent translatable
                && translatable.key().equals(KEY);
    }
}
