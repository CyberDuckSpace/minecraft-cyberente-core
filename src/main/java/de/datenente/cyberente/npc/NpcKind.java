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

import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Something NPCs of {@code /npc} can do, added with {@link Npcs#register}. The target is empty for kinds without one. All but
 * {@link #click} is asked again and again, from any thread.
 */
public interface NpcKind {

    /** Its word in {@code /npc create} and in the file. Never change it: NPCs would lose what they do. */
    String id();

    /** Name and look, unless an admin has chosen others. */
    NpcLook look(String target);

    /** What an NPC says to a player who comes close; empty if it stays silent. */
    default Optional<Component> greeting(Player player, String target) {
        return Optional.empty();
    }

    /** A player has clicked the NPC. On the player's thread. */
    void click(Player player, String target);

    /** Whether an NPC needs to know more, for example to which server it leads. */
    default boolean needsTarget() {
        return false;
    }

    /** Targets there are right now. */
    default List<String> targets() {
        return List.of();
    }

    /** The target an admin means by what he has typed; empty if there is none. */
    default Optional<String> findTarget(String typed) {
        return targets().stream()
                .filter(target -> target.equalsIgnoreCase(typed))
                .findFirst();
    }

    /** What an admin needs besides {@link Npcs#PERMISSION} to choose this kind. */
    default Optional<String> permission() {
        return Optional.empty();
    }
}
