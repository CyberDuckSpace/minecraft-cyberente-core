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
package de.datenente.cyberente.features;

import java.util.Optional;

/**
 * Something a server admin can switch on and off. An enum of the plugin lists them.
 *
 * @param <S> the enum
 */
public interface Switch<S extends Switch<S>> {

    /** The name in the file. */
    String id();

    /** The name in commands: snake_case like the names of Minecraft, while the file has camelCase (User, 2026-12-30). */
    default String word() {
        return snakeCase(id());
    }

    /** {@code armoredCar} to {@code armored_car}; names that are snake_case already stay. */
    static String snakeCase(String camelCase) {
        StringBuilder word = new StringBuilder(camelCase.length() + 4);
        for (char letter : camelCase.toCharArray()) {
            if (Character.isUpperCase(letter)) {
                if (!word.isEmpty()) word.append('_');
                word.append(Character.toLowerCase(letter));
            } else {
                word.append(letter);
            }
        }
        return word.toString();
    }

    /** The text that describes it to admins, a few words. */
    String messageKey();

    /** The text of its group in the window, for example "Reisen". The core has some: {@code features.group.*}. */
    default Optional<String> groupKey() {
        return Optional.empty();
    }

    /** Without this one the switch does nothing, whatever it says itself. */
    default Optional<S> parent() {
        return Optional.empty();
    }

    /** Whether a change only counts after the next start of the server. */
    default boolean needsRestart() {
        return false;
    }
}
