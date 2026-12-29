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
package de.datenente.cyberente.features;

import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.messages.Messages;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;

/**
 * The switches of one plugin with the texts about them.
 *
 * @param permission who may see and change them
 * @param command what comes before {@code enable} and {@code disable}, with the slash
 * @param texts of the plugin
 */
record SwitchList<S extends Enum<S> & Switch<S>>(
        PluginTab plugin, String permission, String command, Switches<S> switches, Messages texts) {

    /** @param key of its text; empty for those without a group */
    record Group<S>(Optional<String> key, List<S> features) {}

    /** In the order of the enum; those without a group at the end. */
    List<Group<S>> groups() {
        Map<String, List<S>> groups = new LinkedHashMap<>();
        List<S> others = new ArrayList<>();
        for (S feature : this.switches.all()) {
            feature.groupKey()
                    .map(key -> groups.computeIfAbsent(key, unused -> new ArrayList<>()))
                    .orElse(others)
                    .add(feature);
        }
        List<Group<S>> all = new ArrayList<>();
        groups.forEach((key, features) -> all.add(new Group<>(Optional.of(key), features)));
        if (!others.isEmpty()) all.add(new Group<>(Optional.empty(), others));
        return all;
    }

    /** For example "Lobby: an". */
    Component label(S feature) {
        return this.texts.text(this.switches.stateOf(feature).messageKey(), feature.word());
    }

    /** What it is, what it needs and when it counts. */
    Component hint(S feature) {
        List<Component> parts = Stream.concat(Stream.of(this.texts.text(feature.messageKey())), notes(feature).stream())
                .toList();
        return Component.join(JoinConfiguration.separator(this.texts.text("features.separator")), parts);
    }

    private List<Component> notes(S feature) {
        List<Component> notes = new ArrayList<>();
        feature.parent()
                .filter(parent -> !this.switches.isSwitchedOn(parent))
                .ifPresent(parent -> notes.add(this.texts.text("features.note.needs", parent.word())));
        if (feature.needsRestart()) notes.add(this.texts.text("features.note.restart"));
        return notes;
    }

    /** What to tell whoever has just changed it. */
    Component news(S feature) {
        SwitchState state = this.switches.stateOf(feature);
        Component news = label(feature);
        if (state == SwitchState.ON_AFTER_RESTART || state == SwitchState.OFF_AFTER_RESTART) {
            return Component.textOfChildren(news, Component.space(), this.texts.text("features.restart"));
        }
        if (state != SwitchState.WAITING) return news;
        String parent = feature.parent().map(Switch::word).orElse("");
        return Component.textOfChildren(
                news, this.texts.text("features.separator"), this.texts.text("features.note.needs", parent));
    }
}
