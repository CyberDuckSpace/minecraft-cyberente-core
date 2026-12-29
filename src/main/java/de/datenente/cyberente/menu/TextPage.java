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

import de.datenente.cyberente.messages.Messages;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * A page of text, with buttons that run commands. For Bedrock players, who have no click and hover events in
 * the chat; Geyser shows it as a form.
 */
public class TextPage {

    /** Width of the text in pixels. */
    public static final int TEXT_WIDTH = DialogMenu.WIDE;

    /** @param command the command without the slash, run as the player, who needs its permission */
    public record CommandButton(Component label, String command) {}

    private final Menus menus;

    public TextPage(Menus menus) {
        this.menus = menus;
    }

    /** @deprecated {@link #TextPage(Menus)} */
    @Deprecated
    public TextPage(MenuDialogs dialogs, Messages messages) {
        this(dialogs.menus());
    }

    /** On the player's thread. Without buttons there is only one to close it. */
    public void show(Player player, Component title, List<Component> lines, List<CommandButton> commands) {
        Component text = Component.join(JoinConfiguration.newlines(), lines);
        if (commands.isEmpty()) {
            this.menus.show(player, Menu.text(title, text, this.menus.close()));
            return;
        }
        Menu.Builder menu = Menu.list(title).text(text).oneColumn().exit(this.menus.close());
        for (CommandButton command : commands) {
            menu.button(MenuEntry.of(
                    command.label(), Material.WRITABLE_BOOK, clicker -> clicker.performCommand(command.command())));
        }
        this.menus.show(player, menu.build());
    }
}
