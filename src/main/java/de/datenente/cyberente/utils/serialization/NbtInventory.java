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

import java.io.IOException;
import java.util.Base64;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Item arrays as text, for files and database columns: the bytes of {@link ItemStack#serializeItemsAsBytes} in Base64 behind
 * {@link #PREFIX}. The server brings items of older versions up to date. Text without the prefix is from before Core 3.1.0
 * and stays readable ({@link OldItems}).
 */
public final class NbtInventory {

    /** No character of Base64, so old text never starts like this. */
    static final String PREFIX = "paper:";

    private NbtInventory() {}

    /** @param items {@code null} for empty slots, which are kept */
    public static String itemStackArrayToBase64(@Nullable ItemStack[] items) {
        return PREFIX + Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(items));
    }

    /**
     * @return the items, {@code null} for empty slots
     * @throws IOException if this are no items
     */
    public static @Nullable ItemStack[] itemStackArrayFromBase64(@Nullable String text) throws IOException {
        if (text == null || text.isBlank()) throw new IOException("No items to read");
        boolean old = !text.startsWith(PREFIX);
        try {
            // MIME also accepts line breaks
            byte[] bytes = Base64.getMimeDecoder().decode(old ? text : text.substring(PREFIX.length()));
            @Nullable ItemStack[] items = old ? OldItems.read(bytes) : ItemStack.deserializeItemsFromBytes(bytes);
            for (int i = 0; i < items.length; i++) {
                if (items[i] != null && items[i].isEmpty()) items[i] = null;
            }
            return items;
        } catch (RuntimeException ex) {
            throw new IOException("Could not read the items", ex);
        }
    }
}
