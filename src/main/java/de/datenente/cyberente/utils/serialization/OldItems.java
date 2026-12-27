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
package de.datenente.cyberente.utils.serialization;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Reads item arrays that the Item-NBT-API wrote (CyberEnte up to 3.10): one NBT compound with {@code size} and
 * {@code items}, each item with its {@code Slot}. Every item is passed on alone, as {@link ItemStack#deserializeBytes}
 * expects it.
 */
final class OldItems {

    private static final String SIZE = "size";
    private static final String ITEMS = "items";
    private static final String SLOT = "Slot";
    private static final String DATA_VERSION = "DataVersion";
    /** More than any inventory has; a broken size must not fill the memory. */
    private static final int MAX_SIZE = 10_000;

    private OldItems() {}

    static @Nullable ItemStack[] read(byte[] compressed) throws IOException {
        Map<String, Nbt.Tag> root;
        try (GZIPInputStream input = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
            root = Nbt.read(input);
        }
        if (!(value(root, SIZE) instanceof Integer size) || size < 0 || size > MAX_SIZE) {
            throw new IOException("This is no item array");
        }
        @Nullable ItemStack[] items = new ItemStack[size];
        if (!(value(root, ITEMS) instanceof Nbt.TagList list)) return items;
        for (Object entry : list.values()) {
            Map<String, Nbt.Tag> item = Nbt.compound(entry);
            if (!(value(item, SLOT) instanceof Number slot) || slot.intValue() < 0 || slot.intValue() >= size) {
                throw new IOException("An item has no usable slot");
            }
            items[slot.intValue()] = item(item);
        }
        return items;
    }

    private static ItemStack item(Map<String, Nbt.Tag> item) throws IOException {
        item.remove(SLOT);
        // Without a version the text is from this version of the server, as far as anyone can tell
        item.putIfAbsent(DATA_VERSION, Nbt.Tag.of(Bukkit.getUnsafe().getDataVersion()));
        return ItemStack.deserializeBytes(Nbt.compress(item));
    }

    private static @Nullable Object value(Map<String, Nbt.Tag> compound, String key) {
        Nbt.Tag tag = compound.get(key);
        return tag == null ? null : tag.value();
    }
}
