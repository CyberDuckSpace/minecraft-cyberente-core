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

import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.network.Whereabouts;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.Component;

/**
 * What others may see of a player. Somebody hidden, somebody who keeps his online status to himself and somebody offline
 * look exactly the same.
 */
final class FriendView {

    private final FriendBook book;
    private final Whereabouts whereabouts;
    private final PlayerNames names;

    FriendView(FriendBook book, Whereabouts whereabouts, PlayerNames names) {
        this.book = book;
        this.whereabouts = whereabouts;
        this.names = names;
    }

    /** Name of the server; empty if he counts as offline. */
    Optional<String> serverOf(UUID player) {
        return this.book.has(player, FriendSetting.ONLINE) ? this.whereabouts.serverOf(player) : Optional.empty();
    }

    /** Only in his own style while others see him: the style is only known of players who are here. */
    Component name(Person player) {
        return serverOf(player.id()).isPresent()
                ? this.names.of(player.id(), player.name())
                : Component.text(player.name());
    }
}
