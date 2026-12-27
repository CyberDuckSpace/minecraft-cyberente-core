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

import io.papermc.paper.event.player.AsyncChatEvent;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Queues chat, joins and leaves for the other servers, once all other plugins had their say. */
final class NetworkListener implements Listener {

    private static final Duration DROP_LOG_PERIOD = Duration.ofMinutes(1);

    private final Logger logger;
    private final NetworkSettings settings;
    private final NetworkLink link;
    private final Outbox outbox;
    private final Consumer<Player> onJoin;
    private final AtomicLong toldAboutDropsAt = new AtomicLong(System.nanoTime() - DROP_LOG_PERIOD.toNanos());

    NetworkListener(Logger logger, NetworkSettings settings, NetworkLink link, Outbox outbox, Consumer<Player> onJoin) {
        this.logger = logger;
        this.settings = settings;
        this.link = link;
        this.outbox = outbox;
        this.onJoin = onJoin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!this.settings.chat()) return;
        // Not for everybody here (a private channel of another plugin), so not for other servers either
        if (!event.viewers().containsAll(Bukkit.getOnlinePlayers())) return;
        Player player = event.getPlayer();
        Component line =
                event.renderer().render(player, player.displayName(), event.message(), Bukkit.getConsoleSender());
        queue(MessageKind.CHAT, SafeText.toJson(line));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        this.onJoin.accept(event.getPlayer());
        this.link.playersChanged();
        // Without a message the player joins silently (vanish)
        if (this.settings.joinMessages() && event.joinMessage() != null) {
            queue(MessageKind.JOIN, event.getPlayer().getName());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.link.playersChanged();
        if (this.settings.joinMessages() && event.quitMessage() != null) {
            queue(MessageKind.LEAVE, event.getPlayer().getName());
        }
    }

    private void queue(MessageKind kind, String content) {
        if (this.outbox.add(kind, content)) return;
        long now = System.nanoTime();
        long last = this.toldAboutDropsAt.get();
        if (now - last < DROP_LOG_PERIOD.toNanos() || !this.toldAboutDropsAt.compareAndSet(last, now)) return;
        this.logger.warning("Too many messages for the other servers, some are left out.");
    }
}
