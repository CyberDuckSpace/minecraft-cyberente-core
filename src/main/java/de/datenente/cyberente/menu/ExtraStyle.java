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

import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * A style only one {@link MenuArea} has, for example the hotbar of vehicles. The core offers it in {@code /settings} and
 * saves the choice; what it does is up to the plugin, which asks {@link MenuArea#styleOf}.
 *
 * @param id lower case letters, digits, {@code -} and {@code _}; different from those of {@link MenuStyle}
 * @param possible who can use it; everyone else gets the standard, also if he chose it on another device
 */
public record ExtraStyle(String id, Component name, MenuIcon icon, Predicate<Player> possible) implements AreaStyle {

    public ExtraStyle {
        MenuArea.checkId(id);
        if (MenuStyle.byId(id).isPresent()) throw new IllegalArgumentException("The core has a style " + id);
    }

    /** For everyone. */
    public ExtraStyle(String id, Component name, MenuIcon icon) {
        this(id, name, icon, player -> true);
    }

    @Override
    public boolean isPossible(Player player) {
        return this.possible.test(player);
    }
}
