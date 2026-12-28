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
package de.datenente.cyberente.whitelist;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerKickEvent;

/** Whoever is taken off the list while he plays has to leave, OPs do not. */
final class WhitelistWatch implements Consumer<Snapshot> {

    private final TaskScheduler scheduler;
    private final Messages messages;

    WhitelistWatch(TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** From any thread. */
    @Override
    public void accept(Snapshot now) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (now.mustLeave(player.getUniqueId())) this.scheduler.runOn(player, () -> sendAway(player), null);
        }
    }

    private void sendAway(Player player) {
        if (player.isOp()) return;
        player.kick(this.messages.text("whitelist.kick.removed"), PlayerKickEvent.Cause.WHITELIST);
    }
}
