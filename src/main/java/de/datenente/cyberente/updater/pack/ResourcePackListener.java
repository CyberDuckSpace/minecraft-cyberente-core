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
package de.datenente.cyberente.updater.pack;

import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

/**
 * Sends the CyberEnte resource pack to Java players on join ({@code updater.json}, {@code resourcePack.java}). If it
 * fails, it is sent once more; who still does not have it or declines gets a link. Players of different regions come
 * from different threads (Folia), hence the concurrent set.
 */
public class ResourcePackListener implements Listener {

    private static final long RETRY_TICKS = 100L;

    private final Consumer<Player> send;
    private final Consumer<Player> offer;
    private final TaskScheduler scheduler;
    private final Logger logger;
    /** It failed once since they joined. */
    private final Set<UUID> failed = ConcurrentHashMap.newKeySet();

    /**
     * @param send sends the pack
     * @param offer tells a player without the pack where it is
     */
    public ResourcePackListener(Consumer<Player> send, Consumer<Player> offer, TaskScheduler scheduler, Logger logger) {
        this.send = send;
        this.offer = offer;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent joinEvent) {
        this.send.accept(joinEvent.getPlayer());
    }

    @EventHandler
    public void onResourcePackStatus(PlayerResourcePackStatusEvent statusEvent) {
        if (!ResourcePackSender.PACK_ID.equals(statusEvent.getID())) return;
        Player player = statusEvent.getPlayer();
        switch (statusEvent.getStatus()) {
            case DECLINED -> this.offer.accept(player);
            case FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL -> onFailure(player, statusEvent.getStatus());
            default -> {
                // still loading, loaded or taken away
            }
        }
    }

    private void onFailure(Player player, PlayerResourcePackStatusEvent.Status status) {
        boolean first = this.failed.add(player.getUniqueId());
        this.logger.warning("The resource pack did not load for " + player.getName() + " (" + status + ")"
                + (first ? ", sending it once more" : ""));
        if (first) {
            this.scheduler.runOnLater(player, () -> this.send.accept(player), null, RETRY_TICKS);
        } else {
            this.offer.accept(player);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent quitEvent) {
        this.failed.remove(quitEvent.getPlayer().getUniqueId());
    }
}
