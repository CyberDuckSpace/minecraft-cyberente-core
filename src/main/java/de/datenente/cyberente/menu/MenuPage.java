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

import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.Nullable;

/**
 * The part of a {@link Menu} a player sees at once, with everything the core adds. A style only has to draw it.
 *
 * @param number of the page, from 1
 * @param previous turns back; null on the first page
 * @param search null if there is none
 * @param next null on the last page
 * @param exit the way out at the bottom; null for a question
 */
record MenuPage(
        Menu.Kind kind,
        Component title,
        List<Component> texts,
        List<MenuInput> inputs,
        List<MenuEntry> tabs,
        List<MenuEntry> buttons,
        int number,
        int pages,
        @Nullable MenuEntry previous,
        @Nullable MenuEntry search,
        @Nullable MenuEntry next,
        @Nullable MenuEntry exit,
        int columns,
        boolean staysOpen) {

    /** A shorter list needs no search. */
    static final int SEARCH_FROM = 10;

    /** What turns the pages. */
    List<MenuEntry> bar() {
        return Stream.of(this.previous, this.search, this.next)
                .filter(button -> button != null)
                .toList();
    }

    /** The same page with other tabs and buttons, for a style that marks them in their text. */
    MenuPage with(UnaryOperator<MenuEntry> change) {
        return with(
                this.texts,
                this.tabs.stream().map(change).toList(),
                this.buttons.stream().map(change).toList());
    }

    /** The same page with other texts above the buttons. */
    MenuPage withBody(UnaryOperator<Component> change) {
        return with(this.texts.stream().map(change).toList(), this.tabs, this.buttons);
    }

    MenuPage with(List<Component> texts, List<MenuEntry> buttons) {
        return with(texts, this.tabs, buttons);
    }

    private MenuPage with(List<Component> texts, List<MenuEntry> tabs, List<MenuEntry> buttons) {
        return new MenuPage(
                this.kind,
                this.title,
                texts,
                this.inputs,
                tabs,
                buttons,
                this.number,
                this.pages,
                this.previous,
                this.search,
                this.next,
                this.exit,
                this.columns,
                this.staysOpen);
    }

    /** The same page with other texts everywhere but at the inputs. */
    MenuPage withTexts(UnaryOperator<Component> change) {
        UnaryOperator<MenuEntry> button = entry -> entry == null ? null : entry.withTexts(change);
        return new MenuPage(
                this.kind,
                change.apply(this.title),
                this.texts.stream().map(change).toList(),
                this.inputs,
                this.tabs.stream().map(button).toList(),
                this.buttons.stream().map(button).toList(),
                this.number,
                this.pages,
                button.apply(this.previous),
                button.apply(this.search),
                button.apply(this.next),
                button.apply(this.exit),
                this.columns,
                this.staysOpen);
    }

    // region Rules
    /** The buttons that contain every word, in their text or their hint. */
    static List<MenuEntry> matching(List<MenuEntry> buttons, String search) {
        List<String> words = Stream.of(search.toLowerCase(Locale.ROOT).split("\\s+"))
                .filter(word -> !word.isEmpty())
                .toList();
        if (words.isEmpty()) return buttons;
        return buttons.stream()
                .filter(button -> {
                    String text = plain(button);
                    return words.stream().allMatch(text::contains);
                })
                .toList();
    }

    private static String plain(MenuEntry button) {
        PlainTextComponentSerializer plain = PlainTextComponentSerializer.plainText();
        String hint = button.hint() == null ? "" : plain.serialize(button.hint());
        return (plain.serialize(button.label()) + " " + hint).toLowerCase(Locale.ROOT);
    }

    static int pages(int count, int perPage) {
        return Math.max(1, Math.ceilDiv(count, perPage));
    }

    /** @param page from 0 */
    static List<MenuEntry> part(List<MenuEntry> buttons, int page, int perPage) {
        int from = page * perPage;
        return buttons.subList(from, Math.min(buttons.size(), from + perPage));
    }
    // endregion
}
