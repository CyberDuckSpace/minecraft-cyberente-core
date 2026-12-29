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
package de.datenente.cyberente.core;

import de.datenente.cyberente.features.Switch;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** What is off until an admin switches it on, in {@code config.json} or with {@code /cyberente enable}. */
public enum CoreFeature implements Switch<CoreFeature> {
    PARTY("party", "core.feature.party", "features.group.people", CoreObject::getParty),
    FRIENDS("friends", "core.feature.friends", "features.group.people", CoreObject::getFriends),
    NAMES("names", "core.feature.names", "features.group.people", CoreObject::getNames),
    BLINDNESS("blindness", "core.feature.blindness", "features.group.travel", CoreObject::getBlindness),
    NPC("npc", "core.feature.npc", "features.group.admin", CoreObject::getNpc),
    COINS("coins", "core.feature.coins", "features.group.economy", CoreObject::getCoins),
    WHITELIST("whitelist", "core.feature.whitelist", "features.group.admin", CoreObject::getWhitelist);

    private final String id;
    private final String messageKey;
    private final String groupKey;
    private final Function<CoreObject, CoreObject.Switch> place;

    CoreFeature(String id, String messageKey, String groupKey, Function<CoreObject, CoreObject.Switch> place) {
        this.id = id;
        this.messageKey = messageKey;
        this.groupKey = groupKey;
        this.place = place;
    }

    /** Its name in the file and in commands. */
    @Override
    public String id() {
        return this.id;
    }

    /** Message key of what it is. */
    @Override
    public String messageKey() {
        return this.messageKey;
    }

    @Override
    public Optional<String> groupKey() {
        return Optional.of(this.groupKey);
    }

    /** Database, commands and listeners of a feature are only set up at the start. */
    @Override
    public boolean needsRestart() {
        return true;
    }

    public static List<String> ids() {
        return Arrays.stream(values()).map(CoreFeature::id).toList();
    }

    public static Optional<CoreFeature> byId(String id) {
        return Arrays.stream(values())
                .filter(feature -> feature.id.equalsIgnoreCase(id))
                .findFirst();
    }

    CoreObject.Switch in(CoreObject config) {
        return this.place.apply(config);
    }
}
