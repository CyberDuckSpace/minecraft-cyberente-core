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

import java.util.Optional;
import java.util.OptionalDouble;

/** What a player filled in. The values come from the client, so check them like a command. */
public interface MenuAnswers {

    /** Of a menu without inputs. */
    MenuAnswers NONE = new MenuAnswers() {
        @Override
        public Optional<String> text(String key) {
            return Optional.empty();
        }

        @Override
        public OptionalDouble number(String key) {
            return OptionalDouble.empty();
        }
    };

    /** The text of a {@link MenuInput.Text} or the id of the option of a {@link MenuInput.Choice}. */
    Optional<String> text(String key);

    /** The number of a {@link MenuInput.Range}. */
    OptionalDouble number(String key);
}
