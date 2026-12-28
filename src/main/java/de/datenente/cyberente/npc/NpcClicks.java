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
package de.datenente.cyberente.npc;

import de.datenente.cyberente.messages.Messages;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import org.bukkit.entity.Player;

/** What happens when a player clicks an NPC of {@link NpcsFile}. On the player's thread. */
final class NpcClicks {

    /** Between two clicks of a player, on whatever NPC. */
    static final Duration COOLDOWN = Duration.ofSeconds(1);

    /** How long {@code /npc remove} waits for a click. */
    static final Duration REMOVE_TIME = Duration.ofSeconds(30);

    private final NpcsFile file;
    private final NpcKinds kinds;
    private final PlacedNpcs npcs;
    private final Messages messages;
    private final LongSupplier clock;

    private final Map<UUID, Long> clicked = new ConcurrentHashMap<>();
    private final Map<UUID, Long> removing = new ConcurrentHashMap<>();

    /** @param clock in nanoseconds */
    NpcClicks(NpcsFile file, NpcKinds kinds, PlacedNpcs npcs, Messages messages, LongSupplier clock) {
        this.file = file;
        this.kinds = kinds;
        this.npcs = npcs;
        this.messages = messages;
        this.clock = clock;
    }

    /** The next NPC the player clicks is removed. */
    void removeNext(Player player) {
        this.removing.put(player.getUniqueId(), this.clock.getAsLong());
    }

    void click(Player player, String id) {
        Optional<SavedNpc> npc = this.file.find(id);
        if (npc.isEmpty()) return;
        long now = this.clock.getAsLong();
        this.removing.values().removeIf(since -> now - since > REMOVE_TIME.toNanos());
        this.clicked.values().removeIf(since -> now - since >= COOLDOWN.toNanos());
        boolean tooFast = this.clicked.putIfAbsent(player.getUniqueId(), now) != null;
        if (this.removing.remove(player.getUniqueId()) != null && player.hasPermission(Npcs.PERMISSION)) {
            this.npcs.remove(id);
            this.messages.send(player, "npc.removed", npc.get().number());
        } else if (!tooFast) {
            act(player, npc.get());
        }
    }

    private void act(Player player, SavedNpc npc) {
        this.kinds
                .find(npc.kind())
                .ifPresentOrElse(
                        kind -> kind.click(player, npc.target()),
                        () -> this.messages.send(player, "npc.unknown.click"));
    }
}
