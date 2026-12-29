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
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import org.jspecify.annotations.Nullable;

/**
 * A menu for the window of the mod. Its buttons and inputs are all an answer of the mod can name; their numbers are the
 * places in {@link #buttons()}.
 *
 * @param search the field to search in; null if there is none
 */
record ModMenu(MenuPage page, @Nullable Search search) {

    /** Letters of all texts together; each can take up to 6 bytes. */
    private static final int MAX_TYPED = ModAnswer.MAX_BYTES / 8;

    /** @param start gets the text; an empty one ends the search */
    record Search(MenuInput.Text field, MenuEntry start) {}

    /** Every button, in the order of their numbers. */
    List<MenuEntry> buttons() {
        List<MenuEntry> all = new ArrayList<>(this.page.tabs());
        all.addAll(this.page.buttons());
        if (this.page.previous() != null) all.add(this.page.previous());
        if (this.page.next() != null) all.add(this.page.next());
        if (this.page.exit() != null) all.add(this.page.exit());
        if (this.search != null) all.add(this.search.start());
        return all;
    }

    /** Empty for a number no button has, and for one that is locked. */
    Optional<MenuEntry> button(int number) {
        List<MenuEntry> all = buttons();
        return number < 0 || number >= all.size()
                ? Optional.empty()
                : Optional.of(all.get(number)).filter(button -> !button.locked());
    }

    /** Whether everything a player can type fits into an answer. */
    boolean isAnswerable() {
        return this.page.inputs().stream()
                        .mapToInt(input -> input instanceof MenuInput.Text text ? text.maxLength() : 0)
                        .sum()
                <= MAX_TYPED;
    }

    /** What can be filled in for this button. */
    private List<MenuInput> inputs(MenuEntry button) {
        return this.search != null && button == this.search.start() ? List.of(this.search.field()) : this.page.inputs();
    }

    /** Whether the window goes after a click on this button if no other menu comes. */
    boolean closesAfter(MenuEntry button) {
        return !this.page.staysOpen() || button == this.page.exit();
    }

    /**
     * What the player filled in.
     *
     * @return empty if the mod could not have sent it: the texts, options and numbers do not fit the inputs
     */
    Optional<MenuAnswers> answers(MenuEntry button, ModAnswer answer) {
        List<MenuInput> inputs = inputs(button);
        boolean known = answer.values().keySet().stream()
                .allMatch(key -> inputs.stream().anyMatch(input -> input.key().equals(key)));
        boolean fits =
                inputs.stream().allMatch(input -> fits(input, answer.values().get(input.key())));
        return known && fits ? Optional.of(new Answers(answer.values())) : Optional.empty();
    }

    private static boolean fits(MenuInput input, @Nullable Object value) {
        return switch (input) {
            case MenuInput.Text text ->
                value instanceof String line
                        && line.length() <= text.maxLength()
                        && line.chars().noneMatch(Character::isISOControl);
            case MenuInput.Choice choice ->
                choice.options().stream().anyMatch(option -> option.id().equals(value));
            case MenuInput.Range range ->
                value instanceof Double number
                        && number.floatValue() >= range.min()
                        && number.floatValue() <= range.max();
        };
    }

    private record Answers(Map<String, Object> values) implements MenuAnswers {

        @Override
        public Optional<String> text(String key) {
            return this.values.get(key) instanceof String text ? Optional.of(text) : Optional.empty();
        }

        @Override
        public OptionalDouble number(String key) {
            return this.values.get(key) instanceof Double number ? OptionalDouble.of(number) : OptionalDouble.empty();
        }
    }
}
