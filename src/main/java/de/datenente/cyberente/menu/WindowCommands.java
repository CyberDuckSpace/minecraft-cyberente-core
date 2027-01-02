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
import de.datenente.cyberente.messages.TextClicks;
import de.datenente.cyberente.scheduler.TaskScheduler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Commands in the text of a window. Only the open chat of the game takes a command into its line, in a dialog such a
 * click does nothing. So it closes the window and writes the command into the chat, to be clicked there.
 */
final class WindowCommands {

    /** A mod that opens the chat with the command by itself listens to it; nothing is ever sent. */
    static final String MOD_CHANNEL = "cyberente:window_commands/1";

    private final TaskScheduler scheduler;
    private final Messages messages;

    /** @param messages with the texts of the core */
    WindowCommands(TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
    }

    Component inDialog(Component text) {
        return TextClicks.changed(text, this::reachable);
    }

    /** On the player's thread. */
    Component inMod(Player player, Component text) {
        return player.getListeningPluginChannels().contains(MOD_CHANNEL) ? text : inDialog(text);
    }

    private Component reachable(Component part) {
        ClickEvent<?> click = part.clickEvent();
        if (click == null || click.action() != ClickEvent.Action.SUGGEST_COMMAND) return part;
        return click.payload() instanceof ClickEvent.Payload.Text command
                ? part.clickEvent(writes(command.value()))
                : part;
    }

    private ClickEvent<?> writes(String command) {
        return ClickEvent.callback(
                audience -> {
                    if (audience instanceof Player player) {
                        this.scheduler.runOn(player, () -> write(player, command), null);
                    }
                },
                ClickCallback.Options.builder()
                        .uses(ClickCallback.UNLIMITED_USES)
                        .lifetime(Menus.CALLBACK_LIFETIME)
                        .build());
    }

    private void write(Player player, String command) {
        Menus.closeWindowOf(player);
        Component hint = this.messages.text("chat.suggest-hint");
        this.messages.send(
                player,
                "chat.suggest",
                Component.text(command, NamedTextColor.YELLOW)
                        .clickEvent(ClickEvent.suggestCommand(command))
                        .hoverEvent(HoverEvent.showText(hint)));
    }
}
