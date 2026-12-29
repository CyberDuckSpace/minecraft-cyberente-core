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

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.Nullable;

/**
 * The inventories our plugins open. Our Java mod draws them like its own windows, everybody else sees the usual chest.
 * Slots, clicks and items are the same for both.
 *
 * <p>The mod knows them by a mark in the title: text that shift-click would put into the chat. Titles cannot be
 * clicked, so nobody else notices it.
 */
public final class OwnWindow {

    /** Ends with the version, as the channels in {@link ModWindows}: a mod only draws marks it knows. */
    static final String MARK = "cyberente:window/1";

    private OwnWindow() {}

    /** Instead of {@link Bukkit#createInventory(InventoryHolder, int, Component)}. */
    public static Inventory create(@Nullable InventoryHolder holder, int size, Component title) {
        return Bukkit.createInventory(holder, size, marked(title));
    }

    static Component marked(Component title) {
        return title.insertion(MARK);
    }
}
