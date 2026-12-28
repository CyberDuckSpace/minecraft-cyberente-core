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
package de.datenente.cyberente.items;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.BooleanSupplier;

/** What the plugins add to the game, by the word for a command; each can be off together with its feature. */
public final class ExtraRegistry<T> {

    private record Entry<T>(BooleanSupplier enabled, T value) {}

    private final Map<String, Entry<T>> entries = new ConcurrentSkipListMap<>();

    /**
     * Only in the {@code onEnable} of a plugin: the command tree is built afterwards.
     *
     * @param id word for the command, in lower case
     * @param enabled whether its feature is on
     */
    public void add(String id, BooleanSupplier enabled, T value) {
        this.entries.put(id, new Entry<>(enabled, value));
    }

    /** All of them, also those whose feature is off. */
    public List<String> ids() {
        return List.copyOf(this.entries.keySet());
    }

    /** Those whose feature is on. */
    public List<String> available() {
        return this.entries.entrySet().stream()
                .filter(entry -> entry.getValue().enabled().getAsBoolean())
                .map(Map.Entry::getKey)
                .toList();
    }

    /** Empty if there is no such thing; also if its feature is off. */
    public Optional<T> get(String id) {
        return Optional.ofNullable(this.entries.get(id)).map(Entry::value);
    }

    /** Empty if there is no such thing or its feature is off. */
    public Optional<T> find(String id) {
        return Optional.ofNullable(this.entries.get(id))
                .filter(entry -> entry.enabled().getAsBoolean())
                .map(Entry::value);
    }
}
