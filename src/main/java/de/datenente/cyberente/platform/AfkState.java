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
package de.datenente.cyberente.platform;

import java.time.Duration;
import java.util.function.Predicate;
import org.bukkit.entity.Player;

/**
 * Who is away from the keyboard. CyberEnte has the AFK status with its command and hands it over with {@link #use};
 * without it a player counts as away after some minutes without any action.
 */
public final class AfkState {

    static final Duration IDLE = Duration.ofMinutes(5);

    private volatile Predicate<Player> check = AfkState::isIdle;

    /** The rule without CyberEnte: some minutes without any action. */
    public static boolean isIdle(Player player) {
        return player.getIdleDuration().compareTo(IDLE) >= 0;
    }

    /** @param check is asked on any thread */
    public void use(Predicate<Player> check) {
        this.check = check;
    }

    public boolean isAfk(Player player) {
        return this.check.test(player);
    }
}
