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
package de.datenente.cyberente.party;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** When the leader switches the server, the members on the same server come along. */
final class PartyTravel {

    private final Network network;
    private final PartyBook book;
    private final PartyActions actions;
    private final TaskScheduler scheduler;
    private final Messages messages;

    PartyTravel(Network network, PartyBook book, PartyActions actions, TaskScheduler scheduler, Messages messages) {
        this.network = network;
        this.book = book;
        this.actions = actions;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** The player is on the way to that server; on the player's thread. */
    void switched(Player player, String server) {
        // Somebody hidden must not be given away
        if (this.network.isHidden(player)) return;
        this.book
                .of(player.getUniqueId())
                .filter(party -> party.isLeader(player.getUniqueId()) && party.has(PartySetting.TOGETHER))
                .ifPresent(party -> {
                    takeAlong(player, party, server);
                    // A hint for members on other servers
                    this.actions.switched(Person.of(player), this.network.serverName(), server);
                });
    }

    private void takeAlong(Player leader, Party party, String server) {
        Map<String, CompletableFuture<Boolean>> comes = new LinkedHashMap<>();
        // The leader takes the first free place
        int ahead = 1;
        for (PartyMember member : party.members()) {
            Player here = Bukkit.getPlayer(member.id());
            if (here == null || member.id().equals(leader.getUniqueId())) continue;
            comes.put(
                    member.name(),
                    member.follows() ? ask(here, server, ahead++) : CompletableFuture.completedFuture(false));
        }
        CompletableFuture.allOf(comes.values().toArray(CompletableFuture[]::new))
                .thenRun(() -> {
                    List<String> missing = comes.entrySet().stream()
                            .filter(entry -> !entry.getValue().join())
                            .map(Map.Entry::getKey)
                            .toList();
                    if (!missing.isEmpty()) {
                        this.messages.send(leader, "party.travel.missing", String.join(", ", missing));
                    }
                });
    }

    /** On the thread of that player, who is told if it is not possible. */
    private CompletableFuture<Boolean> ask(Player member, String server, int ahead) {
        CompletableFuture<Boolean> comes = new CompletableFuture<>();
        TaskHandle task = this.scheduler.runOn(
                member,
                () -> comes.complete(this.network.bringAlong(member, server, ahead)),
                () -> comes.complete(false));
        if (task == null) comes.complete(false);
        return comes;
    }
}
