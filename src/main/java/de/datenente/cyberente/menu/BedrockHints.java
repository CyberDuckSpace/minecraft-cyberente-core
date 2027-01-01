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

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Hints in a form on Bedrock. There is no mouse to hold over a button, and a button only has room for two lines: whatever is
 * longer is cut off by the client. So a short hint is the second line of its button, and a long one is in the text above
 * the buttons. If that would push the buttons out of sight, a button opens a page with all of them.
 */
final class BedrockHints {

    /** A longer hint is not on its button. */
    private static final int MAX_ON_BUTTON = 90;

    /** About what fits next to each other in a form. */
    private static final int LINE = 33;

    /** About half of a form, so the first buttons can still be seen. */
    private static final int MAX_LINES = 9;

    private BedrockHints() {}

    static boolean isOnButton(@Nullable Component hint) {
        if (hint == null) return false;
        String text = plain(hint);
        return text.length() <= MAX_ON_BUTTON && text.indexOf('\n') < 0;
    }

    /**
     * The same page with its long hints where they can be read.
     *
     * @param more the text of the button for a page of its own
     * @param open shows that page with this text
     */
    static MenuPage readable(MenuPage page, Component more, BiConsumer<Player, Component> open) {
        List<Component> hints = Stream.of(page.tabs(), page.buttons())
                .flatMap(List::stream)
                .filter(button -> button.hint() != null && !isOnButton(button.hint()))
                .map(button -> Component.textOfChildren(button.label(), Component.newline(), button.hint()))
                .<Component>map(hint -> hint)
                .toList();
        if (hints.isEmpty()) return page;
        // Another button next to inputs would lose them, and a question has only two
        boolean hasRoomForButton =
                page.kind() == Menu.Kind.LIST && page.inputs().isEmpty();
        if (hasRoomForButton && hints.stream().mapToInt(BedrockHints::lines).sum() > MAX_LINES) {
            Component all = Component.join(JoinConfiguration.separator(Component.text("\n\n")), hints);
            MenuEntry button = MenuEntry.of(more, Material.BOOK, player -> open.accept(player, all));
            return page.with(page.texts(), added(page.buttons(), List.of(button)));
        }
        return page.with(added(page.texts(), hints), page.buttons());
    }

    private static <T> List<T> added(List<T> first, List<T> then) {
        List<T> all = new ArrayList<>(first);
        all.addAll(then);
        return all;
    }

    private static int lines(Component text) {
        return plain(text)
                .lines()
                .mapToInt(line -> Math.max(1, Math.ceilDiv(line.length(), LINE)))
                .sum();
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }
}
