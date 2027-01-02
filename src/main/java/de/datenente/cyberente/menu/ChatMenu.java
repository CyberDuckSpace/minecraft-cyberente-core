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
import de.datenente.cyberente.messages.TextClicks;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;

/** A menu as list in the chat ({@link MenuStyle#CHAT}): title, information and a line to click per button. */
final class ChatMenu {

    /** With title and texts as many lines as the open chat shows. */
    static final int PAGE = 14;

    private final TaskScheduler scheduler;
    private final Messages messages;
    private final ChatList list;

    ChatMenu(TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.list = new ChatList(messages);
    }

    /** One message, so nothing of others gets in between. */
    Component text(MenuPage page, Viewer viewer) {
        TextComponent.Builder text = Component.text().appendNewline().append(this.list.title(page.title()));
        appendLine(text, page.tabs());
        for (Component line : page.texts()) {
            text.appendNewline().append(this.messages.text("menu.chat.info", line));
        }
        for (MenuEntry button : page.buttons()) {
            Component label = MenuIcons.label(button.icon(), button.label(), viewer);
            text.appendNewline()
                    .append(clickable(this.list.row(this.messages.text("menu.chat.button", label)), button));
        }
        appendLine(text, page.bar());
        MenuEntry exit = page.exit();
        // There is nothing to close in the chat
        if (exit != null && !exit.onlyCloses()) {
            text.appendNewline()
                    .append(clickable(this.list.row(this.messages.text("menu.chat.exit", exit.label())), exit));
        }
        return text.build();
    }

    /** Short buttons next to each other. */
    private void appendLine(TextComponent.Builder text, List<MenuEntry> buttons) {
        if (buttons.isEmpty()) return;
        List<Component> parts = buttons.stream()
                .map(button -> clickable(this.messages.text("menu.chat.short", button.label()), button))
                .toList();
        text.appendNewline().append(Component.join(JoinConfiguration.spaces(), parts));
    }

    private Component clickable(Component line, MenuEntry button) {
        ClickEvent click = ClickEvent.callback(
                audience -> {
                    if (!(audience instanceof Player player)) return;
                    this.scheduler.runOn(player, () -> button.click(player, MenuAnswers.NONE), null);
                },
                Menus.clickOptions());
        return TextClicks.whole(line, click)
                .hoverEvent(button.hint() == null ? this.messages.text("menu.chat.hover") : button.hint());
    }
}
