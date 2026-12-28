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
package de.datenente.cyberente.utils.worlds;

import java.util.List;
import org.bukkit.GameRule;
import org.bukkit.GameRules;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/** The rules a world of ours starts with: no pillager patrols and no wandering traders. */
final class StartRules {

    /** Set once a world has them; what an admin changes later with {@code /gamerule} stays. */
    static final NamespacedKey DONE = new NamespacedKey("cyberente", "start_rules");

    static final List<GameRule<Boolean>> OFF = List.of(GameRules.SPAWN_PATROLS, GameRules.SPAWN_WANDERING_TRADERS);

    private StartRules() {}

    /** On the global region. Also for worlds from before these rules. */
    static void apply(World world) {
        PersistentDataContainer data = world.getPersistentDataContainer();
        if (data.has(DONE)) return;
        OFF.forEach(rule -> world.setGameRule(rule, false));
        data.set(DONE, PersistentDataType.BOOLEAN, true);
    }
}
