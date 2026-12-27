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
package de.datenente.cyberente.inventories;

import de.datenente.cyberente.utils.serialization.NbtInventory;
import java.io.IOException;
import java.util.Arrays;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/** Items as Base64 NBT. Every failure is an {@link IOException}, also those of a missing NBT API. */
final class ItemCodec {

    private ItemCodec() {}

    /** @return at least {@code size} slots, null for empty ones */
    static @Nullable ItemStack[] slots(String contents, int size) throws IOException {
        ItemStack[] items = decode(contents);
        return items.length < size ? Arrays.copyOf(items, size) : items;
    }

    static ItemStack[] decode(String contents) throws IOException {
        try {
            return NbtInventory.itemStackArrayFromBase64(contents);
        } catch (RuntimeException | LinkageError ex) {
            throw new IOException("The NBT API could not read the items", ex);
        }
    }

    static String encode(@Nullable ItemStack[] items) throws IOException {
        try {
            return NbtInventory.itemStackArrayToBase64(items);
        } catch (RuntimeException | LinkageError ex) {
            throw new IOException("The NBT API could not write the items", ex);
        }
    }

    static @Nullable ItemStack item(@Nullable String text) throws IOException {
        return text == null ? null : decode(text)[0];
    }

    static @Nullable String text(@Nullable ItemStack item) throws IOException {
        return isEmpty(item) ? null : encode(new ItemStack[] {item});
    }

    static boolean isEmpty(@Nullable ItemStack item) {
        return item == null || item.isEmpty();
    }
}
