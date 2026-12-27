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

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * A button another plugin adds to the main menu ({@link QuickMenu#addButton}).
 *
 * @param permission only players with it see the button
 * @param shown asked on every open; false hides the button from everyone
 * @param icon its item for players who see menus as chest
 * @param onClick runs on the player's thread
 */
public record MenuButton(
        Component label, String permission, BooleanSupplier shown, Material icon, Consumer<Player> onClick) {

    public MenuButton(Component label, String permission, BooleanSupplier shown, Consumer<Player> onClick) {
        this(label, permission, shown, MenuDialogs.DEFAULT_ICON, onClick);
    }

    /** A button that is always there. */
    public MenuButton(Component label, String permission, Consumer<Player> onClick) {
        this(label, permission, () -> true, onClick);
    }
}
