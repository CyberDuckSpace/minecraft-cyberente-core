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
package de.datenente.cyberente.settings;

import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.messages.Messages;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * An entry of {@code /settings}, see {@link PlayerSettings#add}. Everything runs on the player's thread.
 *
 * @param icon its item for players who see menus as chest
 * @param value what is chosen now, e.g. "an"; asked on every open
 * @param shown whether the player gets the entry, e.g. by his permission; asked on every open and on the click
 * @param onClick changes the setting. It gets a {@link Runnable} that shows the settings again with the new value: run it
 *     at the end, from any thread, or use it as the way back of an own menu
 */
public record PlayerSetting(
        Component label,
        Material icon,
        Function<Player, Component> value,
        Predicate<Player> shown,
        BiConsumer<Player, Runnable> onClick) {

    /** The same, but only these players get it. */
    public PlayerSetting onlyFor(Predicate<Player> players) {
        return new PlayerSetting(this.label, this.icon, this.value, this.shown.and(players), this.onClick);
    }

    /** @param again shows the menu the button is in, from any thread */
    MenuEntry button(Messages messages, Player player, Consumer<Player> again) {
        Component text = messages.text("settings.entry", this.label, this.value.apply(player));
        return MenuEntry.of(text, this.icon, clicker -> {
            // The menu may be older than his rights
            if (this.shown.test(clicker)) this.onClick.accept(clicker, () -> again.accept(clicker));
        });
    }
}
