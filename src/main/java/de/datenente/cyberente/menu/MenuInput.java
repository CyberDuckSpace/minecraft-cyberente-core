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
import net.kyori.adventure.text.Component;

/** Something to fill in. Its key finds the value in {@link MenuAnswers}. */
public sealed interface MenuInput {

    String key();

    Component label();

    /**
     * A line of text.
     *
     * @param initial what is there at first; cut off if it is too long
     */
    record Text(String key, Component label, String initial, int maxLength) implements MenuInput {

        public Text {
            if (maxLength < 1) throw new IllegalArgumentException("No text fits into " + key);
            if (initial.length() > maxLength) initial = initial.substring(0, maxLength);
        }

        public Text(String key, Component label, int maxLength) {
            this(key, label, "", maxLength);
        }
    }

    /** One of a few options. */
    record Choice(String key, Component label, List<Option> options, String initial) implements MenuInput {

        public Choice {
            options = List.copyOf(options);
            String chosen = initial;
            if (options.stream().noneMatch(option -> option.id().equals(chosen))) {
                throw new IllegalArgumentException("There is no option \"" + initial + "\" in " + key);
            }
        }
    }

    record Option(String id, Component label) {}

    /** A number between two others, both included. */
    record Range(String key, Component label, float min, float max, float step, float initial) implements MenuInput {

        public Range {
            if (!(min < max && step > 0 && initial >= min && initial <= max)) {
                throw new IllegalArgumentException("The numbers of " + key + " do not fit");
            }
        }
    }
}
