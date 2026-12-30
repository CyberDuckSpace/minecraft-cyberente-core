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
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** What is off until an admin switches it on, in {@code config.json} or with {@code /core features}. */
public enum CoreFeature implements Switch<CoreFeature> {
    PARTY("party", "core.feature.party", "features.group.people", CoreObject::isParty, CoreObject::setParty),
    NAMES("names", "core.feature.names", "features.group.people", CoreObject::isNames, CoreObject::setNames),
    NPC("npc", "core.feature.npc", "features.group.admin", CoreObject::isNpc, CoreObject::setNpc),
    COINS("coins", "core.feature.coins", "features.group.economy", CoreObject::isCoins, CoreObject::setCoins),
    WHITELIST(
            "whitelist",
            "core.feature.shared-whitelist",
            "features.group.admin",
            config -> config.getWhitelist().isEnabled(),
            (config, on) -> config.getWhitelist().setEnabled(on)),
    /** Own look of forms on Bedrock; the pack for it comes with the resource pack. */
    BEDROCK_FORMS(
            "bedrockForms",
            "core.feature.bedrock-forms",
            "features.group.admin",
            CoreObject::isBedrockForms,
            CoreObject::setBedrockForms);

    private final String id;
    private final String messageKey;
    private final String groupKey;
    private final Predicate<CoreObject> state;
    private final BiConsumer<CoreObject, Boolean> change;

    CoreFeature(
            String id,
            String messageKey,
            String groupKey,
            Predicate<CoreObject> state,
            BiConsumer<CoreObject, Boolean> change) {
        this.id = id;
        this.messageKey = messageKey;
        this.groupKey = groupKey;
        this.state = state;
        this.change = change;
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

    /** Database, commands and listeners of a feature are only set up at the start; forms have none. */
    @Override
    public boolean needsRestart() {
        return this != BEDROCK_FORMS;
    }

    boolean isOn(CoreObject config) {
        return this.state.test(config);
    }

    void set(CoreObject config, boolean on) {
        this.change.accept(config, on);
    }
}
