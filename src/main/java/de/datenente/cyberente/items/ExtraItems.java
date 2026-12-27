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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.bukkit.inventory.ItemStack;

/** The items the plugins add to the game, for {@code /cyberente give}. */
public final class ExtraItems {

    private record Entry(BooleanSupplier enabled, Supplier<ItemStack> item) {}

    private final Map<String, Entry> entries = new ConcurrentSkipListMap<>();

    /**
     * Only in the {@code onEnable} of a plugin: the command tree is built afterwards.
     *
     * @param id word for the command, in lower case
     * @param enabled whether its feature is on
     */
    public void add(String id, BooleanSupplier enabled, Supplier<ItemStack> item) {
        this.entries.put(id, new Entry(enabled, item));
    }

    /** All of them, also those whose feature is off. */
    public List<String> ids() {
        return List.copyOf(this.entries.keySet());
    }

    /** Those that can be given now. */
    public List<String> available() {
        return this.entries.entrySet().stream()
                .filter(entry -> entry.getValue().enabled().getAsBoolean())
                .map(Map.Entry::getKey)
                .toList();
    }

    /** One of it; empty if there is no such item or its feature is off. */
    public Optional<ItemStack> create(String id) {
        return Optional.ofNullable(this.entries.get(id))
                .filter(entry -> entry.enabled().getAsBoolean())
                .map(entry -> entry.item().get());
    }

    /** {@code amount} of an item in stacks of its usual size. */
    public static List<ItemStack> stacks(ItemStack item, int amount) {
        List<ItemStack> stacks = new ArrayList<>();
        int size = item.getMaxStackSize();
        for (int left = amount; left > 0; left -= size) stacks.add(item.asQuantity(Math.min(left, size)));
        return stacks;
    }
}
