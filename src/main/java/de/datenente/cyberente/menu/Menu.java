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
import net.kyori.adventure.text.Component;
import org.jspecify.annotations.Nullable;

/**
 * What is in a menu, without how it looks. {@link Menus} shows it the way the player likes.
 *
 * @param texts above the buttons
 * @param inputs with any, players who like chests or the chat get a dialog, too
 * @param exit the button at the bottom; null for none
 * @param columns of the buttons in a window
 * @param staysOpen a window stays after a click until the next menu replaces it, so the mouse does not jump
 */
public record Menu(
        Kind kind,
        Component title,
        List<Component> texts,
        List<MenuInput> inputs,
        List<MenuEntry> buttons,
        @Nullable MenuEntry exit,
        int columns,
        boolean staysOpen) {

    /** Short buttons next to each other. */
    public static final int COLUMNS = 2;

    enum Kind {
        LIST,
        /** Only a way out. In a dialog closing the page is a click on it. */
        PAGE,
        /** Two buttons: yes and no. */
        QUESTION
    }

    public Menu {
        texts = List.copyOf(texts);
        inputs = List.copyOf(inputs);
        buttons = List.copyOf(buttons);
    }

    /** Buttons to choose from. Without any the player only gets a message. */
    public static Builder list(Component title) {
        return new Builder(title);
    }

    /**
     * Texts or inputs with a single button. On Bedrock an input next to several buttons is awkward, so take this for it.
     * In a dialog closing the page is a click on the button, too.
     */
    public static Menu page(Component title, List<Component> texts, List<MenuInput> inputs, MenuEntry button) {
        return new Menu(Kind.PAGE, title, texts, inputs, List.of(), button, 1, false);
    }

    public static Menu question(Component title, List<Component> texts, MenuEntry yes, MenuEntry no) {
        return new Menu(Kind.QUESTION, title, texts, List.of(), List.of(yes, no), null, COLUMNS, false);
    }

    /** For a list. */
    public static final class Builder {

        private final Component title;
        private final List<Component> texts = new ArrayList<>();
        private final List<MenuInput> inputs = new ArrayList<>();
        private final List<MenuEntry> buttons = new ArrayList<>();
        private @Nullable MenuEntry exit;
        private int columns = COLUMNS;
        private boolean staysOpen;

        private Builder(Component title) {
            this.title = title;
        }

        public Builder text(Component text) {
            this.texts.add(text);
            return this;
        }

        public Builder input(MenuInput input) {
            this.inputs.add(input);
            return this;
        }

        public Builder button(MenuEntry button) {
            this.buttons.add(button);
            return this;
        }

        public Builder buttons(List<MenuEntry> more) {
            this.buttons.addAll(more);
            return this;
        }

        /** Usually {@link Menus#back} or {@link Menus#close}. */
        public Builder exit(MenuEntry button) {
            this.exit = button;
            return this;
        }

        /** Wide buttons, one below the other. */
        public Builder oneColumn() {
            this.columns = 1;
            return this;
        }

        /** For switches: every click has to show a menu again, only the exit closes it. */
        public Builder staysOpen() {
            this.staysOpen = true;
            return this;
        }

        public Menu build() {
            return new Menu(
                    Kind.LIST,
                    this.title,
                    this.texts,
                    this.inputs,
                    this.buttons,
                    this.exit,
                    this.columns,
                    this.staysOpen);
        }
    }
}
