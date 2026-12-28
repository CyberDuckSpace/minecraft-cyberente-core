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

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * A button of a {@link Menu}.
 *
 * @param icon its item in a chest, elsewhere the picture in front of the text
 * @param hint more about it, for example when the mouse is over it; null for nothing
 * @param onClick runs on the player's thread; null if the button only closes the menu
 */
public record MenuEntry(
        Component label,
        MenuIcon icon,
        @Nullable Component hint,
        @Nullable BiConsumer<Player, MenuAnswers> onClick) {

    public static MenuEntry of(Component label, Material icon, Consumer<Player> onClick) {
        return of(label, MenuIcon.of(icon), onClick);
    }

    /** With one of our items: {@code MenuIcon.of(item)}. */
    public static MenuEntry of(Component label, MenuIcon icon, Consumer<Player> onClick) {
        return new MenuEntry(label, icon, null, (player, answers) -> onClick.accept(player));
    }

    /** For a menu with inputs: the click gets what the player filled in. */
    public static MenuEntry withAnswers(Component label, Material icon, BiConsumer<Player, MenuAnswers> onClick) {
        return new MenuEntry(label, MenuIcon.of(icon), null, onClick);
    }

    /** Only closes the menu. */
    public static MenuEntry closing(Component label) {
        return new MenuEntry(label, MenuIcon.of(Material.BARRIER), null, null);
    }

    public MenuEntry withHint(@Nullable Component text) {
        return new MenuEntry(this.label, this.icon, text, this.onClick);
    }

    boolean onlyCloses() {
        return this.onClick == null;
    }

    void click(Player player, MenuAnswers answers) {
        if (this.onClick != null) this.onClick.accept(player, answers);
    }
}
