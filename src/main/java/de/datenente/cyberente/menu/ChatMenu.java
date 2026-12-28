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

import de.datenente.cyberente.menu.MenuIcons.Viewer;
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** A menu as list in the chat ({@link MenuStyle#CHAT}): title, information and a line to click per button. */
final class ChatMenu {

    /** More would push the title out of the chat, which keeps 100 lines. */
    static final int MAX_BUTTONS = 40;

    private final TaskScheduler scheduler;
    private final Messages messages;
    private final ChatList list;

    ChatMenu(TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.list = new ChatList(messages);
    }

    /** One message, so nothing of others gets in between. */
    Component text(
            Component title, List<Component> info, List<MenuEntry> buttons, @Nullable MenuEntry exit, Viewer viewer) {
        TextComponent.Builder text = Component.text().appendNewline().append(this.list.title(title));
        for (Component line : info) {
            text.appendNewline().append(this.messages.text("menu.chat.info", line));
        }
        List<Component> lines = buttons.stream()
                .map(button -> clickable(
                        this.messages.text("menu.chat.button", MenuIcons.label(button.icon(), button.label(), viewer)),
                        button))
                .toList();
        text.appendNewline().append(Component.join(JoinConfiguration.newlines(), lines));
        if (exit != null) {
            text.appendNewline().append(clickable(this.messages.text("menu.chat.exit", exit.label()), exit));
        }
        return text.build();
    }

    private Component clickable(Component line, MenuEntry button) {
        ClickEvent click = ClickEvent.callback(
                audience -> {
                    if (!(audience instanceof Player player)) return;
                    this.scheduler.runOn(player, () -> button.click(player, MenuAnswers.NONE), null);
                },
                MenuDialogs.clickOptions());
        return this.list
                .row(line)
                .hoverEvent(button.hint() == null ? this.messages.text("menu.chat.hover") : button.hint())
                .clickEvent(click);
    }
}
