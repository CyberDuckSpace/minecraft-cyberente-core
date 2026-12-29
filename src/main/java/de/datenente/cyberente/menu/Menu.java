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
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * What is in a menu, without how it looks. {@link Menus} shows it the way the player likes.
 *
 * @param texts above the buttons
 * @param inputs with any, players who like chests or the chat get a dialog, too
 * @param tabs lists next to this one, the one that is open is chosen; on every page
 * @param buttons if they do not fit they get pages
 * @param exit an own button at the bottom; null for the way back or a button that closes, which are both of the core
 * @param back shows the menu before; null if there is none
 * @param columns of the buttons in a window
 * @param staysOpen a window stays after a click until the next menu replaces it, so the mouse does not jump
 * @param searchable whether a long list has a search
 * @param searched what it looks through instead of the buttons; empty for the buttons
 * @param place where the player is in the list
 */
public record Menu(
        Kind kind,
        Component title,
        List<Component> texts,
        List<MenuInput> inputs,
        List<MenuEntry> tabs,
        List<MenuEntry> buttons,
        @Nullable MenuEntry exit,
        @Nullable Consumer<Player> back,
        int columns,
        boolean staysOpen,
        boolean searchable,
        List<MenuEntry> searched,
        MenuPlace place) {

    /** Short buttons next to each other. */
    public static final int COLUMNS = 2;

    /** They have to fit into a row of a chest, next to the i. */
    public static final int MAX_TABS = 7;

    enum Kind {
        LIST,
        /** Only a way out. In a dialog closing the page is a click on it. */
        PAGE,
        /** Like a page, but too long for a chest or the chat. */
        TEXT,
        /** Two buttons: yes and no. */
        QUESTION
    }

    public Menu {
        texts = List.copyOf(texts);
        inputs = List.copyOf(inputs);
        tabs = List.copyOf(tabs);
        buttons = List.copyOf(buttons);
        searched = List.copyOf(searched);
        if (tabs.size() > MAX_TABS) throw new IllegalArgumentException("Too many tabs: " + tabs.size());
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
        return single(Kind.PAGE, title, texts, inputs, List.of(), button, 1);
    }

    /** A long text to read; a dialog for everyone. */
    public static Menu text(Component title, Component text, MenuEntry button) {
        return single(Kind.TEXT, title, List.of(text), List.of(), List.of(), button, 1);
    }

    public static Menu question(Component title, List<Component> texts, MenuEntry yes, MenuEntry no) {
        return single(Kind.QUESTION, title, texts, List.of(), List.of(yes, no), null, COLUMNS);
    }

    private static Menu single(
            Kind kind,
            Component title,
            List<Component> texts,
            List<MenuInput> inputs,
            List<MenuEntry> buttons,
            @Nullable MenuEntry exit,
            int columns) {
        return new Menu(
                kind,
                title,
                texts,
                inputs,
                List.of(),
                buttons,
                exit,
                null,
                columns,
                false,
                false,
                List.of(),
                new MenuPlace());
    }

    /** For a list. */
    public static final class Builder {

        private final Component title;
        private final List<Component> texts = new ArrayList<>();
        private final List<MenuInput> inputs = new ArrayList<>();
        private final List<MenuEntry> tabs = new ArrayList<>();
        private final List<MenuEntry> buttons = new ArrayList<>();
        private @Nullable MenuEntry exit;
        private @Nullable Consumer<Player> back;
        private int columns = COLUMNS;
        private boolean staysOpen;
        private boolean searchable;
        private List<MenuEntry> searched = List.of();
        private MenuPlace place = new MenuPlace();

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

        /** A list next to this one, at most {@link #MAX_TABS}; mark the open one with {@link MenuEntry#withChosen}. */
        public Builder tab(MenuEntry tab) {
            this.tabs.add(tab);
            return this;
        }

        /** There is a menu before this one. Without it the button at the bottom closes the menu. */
        public Builder back(Consumer<Player> to) {
            this.back = to;
            return this;
        }

        /**
         * An own button at the bottom. Only for menus from before {@link #back}: a menu needs neither
         * {@link Menus#back} nor {@link Menus#close} any more.
         */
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

        /** A long list gets a search for the texts and hints of its buttons. */
        public Builder searchable() {
            this.searchable = true;
            return this;
        }

        /** For a list of groups: the search finds what is in them. */
        public Builder searchable(List<MenuEntry> all) {
            this.searched = all;
            return searchable();
        }

        /** For a menu that is shown again after a click: give it the same place, and the player stays on his page. */
        public Builder place(MenuPlace place) {
            this.place = place;
            return this;
        }

        public Menu build() {
            return new Menu(
                    Kind.LIST,
                    this.title,
                    this.texts,
                    this.inputs,
                    this.tabs,
                    this.buttons,
                    this.exit,
                    this.back,
                    this.columns,
                    this.staysOpen,
                    this.searchable,
                    this.searched,
                    this.place);
        }
    }
}
