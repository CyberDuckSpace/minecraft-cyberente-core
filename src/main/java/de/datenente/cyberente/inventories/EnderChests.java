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
package de.datenente.cyberente.inventories;

import de.datenente.cyberente.modes.PlayMode;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Names of the ender chests among the world groups: every mode has one, stored and exchanged like the items of a group. Not
 * possible names of real groups.
 */
final class EnderChests {

    private static final String PREFIX = "?ender_chest" + PlayMode.SEPARATOR;

    private EnderChests() {}

    static String name(PlayMode mode) {
        return PREFIX + mode.id();
    }

    /** {@link #name} the other way round. */
    static PlayMode mode(String name) {
        return new PlayMode(name.substring(PREFIX.length()));
    }

    /** The world groups among these names. */
    static Set<String> groups(Set<String> names) {
        return names.stream().filter(name -> !name.startsWith(PREFIX)).collect(Collectors.toUnmodifiableSet());
    }

    /** The modes whose ender chests are among these names. */
    static Set<PlayMode> modes(Set<String> names) {
        return names.stream()
                .filter(name -> name.startsWith(PREFIX))
                .map(EnderChests::mode)
                .collect(Collectors.toUnmodifiableSet());
    }

    // region Changes from /player
    /** For {@link InventoryEdit#group}: nothing for the main mode, like the changes from before there were modes. */
    static String toEdit(PlayMode mode) {
        return mode.isMain() ? InventoryEdit.CARRIED : name(mode);
    }

    /** The name of the changed ender chest. */
    static String ofEdit(String group) {
        return group.equals(InventoryEdit.CARRIED) ? name(PlayMode.MAIN) : group;
    }
    // endregion
}
