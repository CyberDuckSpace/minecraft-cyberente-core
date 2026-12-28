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

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.event.HoverEvent;
import org.jspecify.annotations.Nullable;

/** Puts styled names into the messages of Minecraft: joins, leaves and deaths. */
final class VanillaNames {

    private VanillaNames() {}

    /**
     * @param message its arguments name players with an entity on hover
     * @param names the styled name of a player; empty leaves him as he is
     */
    static @Nullable Component replace(@Nullable Component message, Function<UUID, Optional<Component>> names) {
        if (!(message instanceof TranslatableComponent text)) return message;
        List<TranslationArgument> arguments = text.arguments().stream()
                .map(argument -> argument.value() instanceof Component name
                        ? TranslationArgument.component(replaceName(name, names))
                        : argument)
                .toList();
        return text.arguments(arguments);
    }

    private static Component replaceName(Component name, Function<UUID, Optional<Component>> names) {
        HoverEvent<?> hover = name.hoverEvent();
        if (hover == null || !(hover.value() instanceof HoverEvent.ShowEntity entity)) return name;
        return names.apply(entity.id())
                // Hover and click of Minecraft stay
                .map(styled -> Component.textOfChildren(styled)
                        .hoverEvent(hover)
                        .clickEvent(name.clickEvent())
                        .insertion(name.insertion()))
                .map(Component.class::cast)
                .orElse(name);
    }
}
