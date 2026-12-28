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
package de.datenente.cyberente.friends;

import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Notices who comes and goes. Whoever leaves only counts as offline after a while: he may switch the server or lose the
 * connection for a moment. Hiding and showing up again (vanish) stays silent, like in the chat.
 */
final class FriendPresence implements Listener {

    /** Long enough to arrive on another server, also on Bedrock. */
    static final Duration SWITCH_TIME = Duration.ofSeconds(20);

    /** After the other lines of the join. */
    private static final long GREETING_DELAY_TICKS = 40L;

    private final FriendActions actions;
    private final FriendDisplay display;
    private final Predicate<Player> hidden;
    private final TaskScheduler scheduler;

    /** Who left a moment ago, with a mark for each time. */
    private final Map<UUID, Object> leaving = new ConcurrentHashMap<>();

    FriendPresence(FriendActions actions, FriendDisplay display, Predicate<Player> hidden, TaskScheduler scheduler) {
        this.actions = actions;
        this.display = display;
        this.hidden = hidden;
        this.scheduler = scheduler;
    }

    /** Last, vanish is restored during the event. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        boolean visible = !this.hidden.test(player);
        // Somebody who comes back hidden counts as gone all the same
        if (visible) this.leaving.remove(player.getUniqueId());
        this.actions
                .arrived(Person.of(player), visible)
                .thenAccept(leftAt -> this.scheduler.runOnLater(
                        player, () -> this.display.greet(player, leftAt), null, GREETING_DELAY_TICKS));
    }

    /** First, vanish is forgotten during the event. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        boolean visible = !this.hidden.test(event.getPlayer());
        this.actions.leaves(player, visible);
        if (!visible) return;
        Object mark = new Object();
        this.leaving.put(player, mark);
        this.scheduler.runAsyncLater(
                () -> {
                    if (this.leaving.remove(player, mark)) this.actions.stayedAway(player);
                },
                SWITCH_TIME);
    }
}
