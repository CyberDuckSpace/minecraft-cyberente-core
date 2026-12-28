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
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * A page of text as dialog, with buttons that run commands. For Bedrock players, who have no click and hover events in
 * the chat; Geyser shows it as a form.
 */
public class TextPage {

    /** Width of the text in pixels. */
    public static final int TEXT_WIDTH = 300;

    /** @param command the command without the slash, run as the player, who needs its permission */
    public record CommandButton(Component label, String command) {}

    private final MenuDialogs dialogs;
    private final Messages messages;

    public TextPage(MenuDialogs dialogs, Messages messages) {
        this.dialogs = dialogs;
        this.messages = messages;
    }

    /** On the player's thread. Without buttons there is only one to close it. */
    public void show(Player player, Component title, List<Component> lines, List<CommandButton> commands) {
        List<DialogBody> body =
                List.of(DialogBody.plainMessage(Component.join(JoinConfiguration.newlines(), lines), TEXT_WIDTH));
        ActionButton close =
                ActionButton.builder(this.messages.text("menu.close")).build();
        if (commands.isEmpty()) {
            this.dialogs.showDialog(player, DialogBase.builder(title).body(body).build(), DialogType.notice(close));
            return;
        }
        List<ActionButton> buttons = commands.stream()
                .map(command -> this.dialogs.button(
                        command.label(),
                        Material.WRITABLE_BOOK,
                        (clicker, view) -> clicker.performCommand(command.command())))
                .toList();
        this.dialogs.show(player, title, body, List.of(), buttons, 1, close);
    }
}
