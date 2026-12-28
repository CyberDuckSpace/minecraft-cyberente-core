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
package de.datenente.cyberente.network;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;

/** Shows messages of the other servers to all players and in the console. */
final class MessageDisplay {

    private final TaskScheduler scheduler;
    private final Messages messages;

    MessageDisplay(TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** From any thread; keeps the order. */
    void show(List<NetworkMessage> received) {
        List<Component> lines =
                received.stream().map(this::line).flatMap(Optional::stream).toList();
        this.scheduler.runGlobal(() -> lines.forEach(line -> {
            Bukkit.getConsoleSender().sendMessage(line);
            Bukkit.getOnlinePlayers().forEach(player -> player.sendMessage(line));
        }));
    }

    private Optional<Component> line(NetworkMessage message) {
        String server = ServerNames.shown(message.server());
        return switch (message.kind()) {
            case CHAT ->
                SafeText.fromJson(message.content())
                        .map(text -> this.messages.text("network.message.chat", server, text));
            case JOIN -> Optional.of(this.messages.text("network.message.join", server, message.content()));
            case LEAVE -> Optional.of(this.messages.text("network.message.leave", server, message.content()));
        };
    }
}
