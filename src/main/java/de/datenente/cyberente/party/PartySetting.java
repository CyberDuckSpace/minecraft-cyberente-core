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

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** What a party can switch on and off. The names are in the database. */
public enum PartySetting {
    /** Members may invite too, not only leader and co-leaders. */
    INVITES("invites", "party.setting.invites", false),
    /** Members may accept missions for the party too, see {@link Party#mayAcceptMissions}. */
    MISSIONS("missions", "party.setting.missions", true),
    /** When the leader switches the server, the others come along. */
    TOGETHER("together", "party.setting.together", true),
    /** Members can hurt each other. */
    DAMAGE("damage", "party.setting.damage", false),
    /**
     * Members only ride in the vehicles of each other, see {@link Party#mayDrive}. The other way round it would be missing in
     * the parties from before.
     */
    PASSENGERS("passengers", "party.setting.passengers", false);

    private static final String SEPARATOR = ",";

    private final String word;
    private final String messageKey;
    private final boolean standard;

    PartySetting(String word, String messageKey, boolean standard) {
        this.word = word;
        this.messageKey = messageKey;
        this.standard = standard;
    }

    /** In the command. */
    String word() {
        return this.word;
    }

    String messageKey() {
        return this.messageKey;
    }

    static Optional<PartySetting> ofWord(String word) {
        return Arrays.stream(values())
                .filter(setting -> setting.word.equalsIgnoreCase(word))
                .findFirst();
    }

    static Optional<PartySetting> ofName(String name) {
        return Arrays.stream(values())
                .filter(setting -> setting.name().equals(name))
                .findFirst();
    }

    /** What is on in a new party. */
    static Set<PartySetting> standard() {
        return Arrays.stream(values()).filter(setting -> setting.standard).collect(Collectors.toUnmodifiableSet());
    }

    static Set<PartySetting> with(Set<PartySetting> settings, PartySetting setting, boolean on) {
        Set<PartySetting> changed = EnumSet.noneOf(PartySetting.class);
        changed.addAll(settings);
        if (on) changed.add(setting);
        else changed.remove(setting);
        return Collections.unmodifiableSet(changed);
    }

    // region Database
    static String toText(Set<PartySetting> settings) {
        return settings.stream().map(PartySetting::name).sorted().collect(Collectors.joining(SEPARATOR));
    }

    /** Settings of a newer version are left out. */
    static Set<PartySetting> fromText(String text) {
        return Arrays.stream(text.split(SEPARATOR))
                .map(PartySetting::ofName)
                .flatMap(Optional::stream)
                .collect(Collectors.toUnmodifiableSet());
    }
    // endregion
}
