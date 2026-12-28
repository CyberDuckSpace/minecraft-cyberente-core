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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.settings.PlayerSetting;
import de.datenente.cyberente.settings.PlayerSettings;
import org.bukkit.entity.Player;

/** The {@link FriendSetting}s in {@code /settings}. */
final class FriendSettings {

    private final FriendBook book;
    private final FriendControl control;
    private final Messages messages;

    FriendSettings(FriendBook book, FriendControl control, Messages messages) {
        this.book = book;
        this.control = control;
        this.messages = messages;
    }

    void addTo(PlayerSettings settings) {
        for (FriendSetting setting : FriendSetting.values()) settings.add(entry(setting));
    }

    private PlayerSetting entry(FriendSetting setting) {
        return new PlayerSetting(
                this.messages.text(setting.messageKey()),
                setting.icon(),
                player -> this.messages.text(isOn(player, setting) ? "common.on" : "common.off"),
                player -> player.hasPermission(Friends.PERMISSION),
                (player, reopen) -> this.control.toggle(player, setting).thenRun(reopen));
    }

    private boolean isOn(Player player, FriendSetting setting) {
        return this.book.has(player.getUniqueId(), setting);
    }
}
