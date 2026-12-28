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

import de.datenente.cyberente.menu.Menu.Kind;
import de.datenente.cyberente.menu.MenuIcons.Viewer;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.function.Consumer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Shows a {@link Menu} the way the player chose in {@code /settings} ({@link MenuStyle}): as dialog (on Bedrock a form),
 * as chest or as list in the chat. The same for all plugins of CyberEnte; none builds windows of its own.
 *
 * <pre>{@code
 * menus.show(player, Menu.list(messages.text(TITLE))
 *         .text(messages.text(PRICES))
 *         .button(MenuEntry.of(messages.text(BUY), Material.EMERALD, this::buy))
 *         .button(MenuEntry.of(messages.text(SELL), Material.GOLD_INGOT, this::sell))
 *         .exit(menus.back(this::openMainMenu))
 *         .build());
 * }</pre>
 *
 * <ul>
 *   <li>Build the menu again on every open, on the player's thread.
 *   <li>A click runs on the player's thread and works once, for 10 minutes. The menu is gone after it; to keep it open,
 *       show it again at the end of the click.
 *   <li>In the chat the other buttons are still there after a click. So check on each click whether it is still allowed.
 *   <li>A menu with inputs is always a dialog, as is one with too many buttons for a chest (36) or the chat (40).
 * </ul>
 */
public final class Menus {

    private final TaskScheduler scheduler;
    private final Messages messages;

    /** The look for players who have not chosen one. */
    private final MenuStyle usual;

    public Menus(TaskScheduler scheduler, Messages messages) {
        this(scheduler, messages, MenuStyle.DIALOG);
    }

    /** @param usual the look for Java players who have not chosen one in {@code /settings} */
    public Menus(TaskScheduler scheduler, Messages messages, MenuStyle usual) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.usual = usual;
    }

    /** An exit that leads to the menu before. */
    public MenuEntry back(Consumer<Player> to) {
        return MenuEntry.of(this.messages.text("menu.back"), Material.ARROW, to);
    }

    public MenuEntry close() {
        return MenuEntry.closing(this.messages.text("menu.close"));
    }

    public void show(Player player, Menu menu) {
        if (menu.kind() == Kind.LIST && menu.buttons().isEmpty()) {
            this.messages.send(player, "menu.empty");
            return;
        }
        if (!showSimple(player, menu)) new DialogMenu(this.scheduler).show(player, menu);
    }

    /** @return false if this menu has to be a dialog */
    boolean showSimple(Player player, Menu menu) {
        if (!menu.inputs().isEmpty()) return false;
        int count = menu.buttons().size();
        return switch (MenuStyle.of(player, this.usual)) {
            case DIALOG -> false;
            case CHEST -> {
                if (count > ChestLayout.MAX_BUTTONS) yield false;
                MenuEntry exit = menu.exit() == null ? close() : menu.exit();
                new ChestMenu(this.scheduler, menu.title(), menu.texts(), menu.buttons(), exit).open(player);
                yield true;
            }
            case CHAT -> {
                if (count > ChatMenu.MAX_BUTTONS) yield false;
                player.sendMessage(new ChatMenu(this.scheduler, this.messages)
                        .text(menu.title(), menu.texts(), menu.buttons(), chatExit(menu), Viewer.of(player)));
                yield true;
            }
        };
    }

    /** There is nothing to close in the chat. */
    private static @Nullable MenuEntry chatExit(Menu menu) {
        MenuEntry exit = menu.exit();
        return exit == null || exit.onlyCloses() ? null : exit;
    }
}
