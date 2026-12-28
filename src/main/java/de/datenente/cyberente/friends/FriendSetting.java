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

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.Material;

/** What a player decides for himself, on all servers. Everything is on until he switches it off. */
public enum FriendSetting {
    /** Others may send requests. */
    REQUESTS("friend.setting.requests", Material.WRITABLE_BOOK),
    /** Friends may follow to the server the player is on. */
    JUMP("friend.setting.jump", Material.ENDER_PEARL),
    /** Friends see whether and where the player is online. */
    ONLINE("friend.setting.online", Material.LIME_DYE),
    /** The player is told about requests and friends who come and go. */
    NOTIFY("friend.setting.notify", Material.BELL);

    private static final String SEPARATOR = ",";

    private final String messageKey;
    private final Material icon;

    FriendSetting(String messageKey, Material icon) {
        this.messageKey = messageKey;
        this.icon = icon;
    }

    /** For the command. */
    String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    String messageKey() {
        return this.messageKey;
    }

    Material icon() {
        return this.icon;
    }

    static List<String> words() {
        return Arrays.stream(values()).map(FriendSetting::word).toList();
    }

    static Optional<FriendSetting> ofWord(String word) {
        return Arrays.stream(values())
                .filter(setting -> setting.word().equalsIgnoreCase(word))
                .findFirst();
    }

    // region Database: the names of those that are off
    static String toText(Collection<FriendSetting> off) {
        return off.stream().map(FriendSetting::name).sorted().collect(Collectors.joining(SEPARATOR));
    }

    /** Ignores names of a newer version. */
    static Set<FriendSetting> fromText(String text) {
        Set<FriendSetting> off = EnumSet.noneOf(FriendSetting.class);
        for (String name : text.split(SEPARATOR)) ofWord(name).ifPresent(off::add);
        return off;
    }
    // endregion
}
