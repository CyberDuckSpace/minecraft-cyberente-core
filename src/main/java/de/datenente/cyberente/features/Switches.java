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

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The switches of a plugin. Listeners, commands and tasks ask {@link #isOn} each time, so a switch works at once; what has
 * to be set up or cleared when it changes is added with {@link #onChange}. A switch that {@link Switch#needsRestart} stays
 * as it was at the start.
 */
public class Switches<S extends Enum<S> & Switch<S>> {

    private final Class<S> type;
    private final SwitchStore<S> store;

    /** The own switches, as in the file; replaced as a whole, read from any thread. */
    private volatile Set<S> switchedOn;

    /** The same when the plugin started. */
    private final Set<S> atStart;

    private final Map<S, List<Consumer<Boolean>>> listeners = new ConcurrentHashMap<>();

    public Switches(Class<S> type, SwitchStore<S> store) {
        this.type = type;
        this.store = store;
        Set<S> on = EnumSet.noneOf(type);
        for (S feature : all()) {
            if (store.isOn(feature)) on.add(feature);
        }
        this.switchedOn = on;
        this.atStart = on;
    }

    // region State
    /** All of them, in the order of the enum. */
    public final List<S> all() {
        return List.of(this.type.getEnumConstants());
    }

    /** The names in commands. */
    public final List<String> words() {
        return all().stream().map(Switch::word).toList();
    }

    /** The one with this name, ignoring case. */
    public final Optional<S> find(String name) {
        return all().stream()
                // The name of the file works too
                .filter(feature ->
                        feature.word().equalsIgnoreCase(name) || feature.id().equalsIgnoreCase(name))
                .findFirst();
    }

    /** Whether a feature works right now: its switch and that of its parent are on. From any thread. */
    public final boolean isOn(S feature) {
        Set<S> switches = feature.needsRestart() ? this.atStart : this.switchedOn;
        return switches.contains(feature) && feature.parent().map(this::isOn).orElse(true);
    }

    /** {@link #isOn} for classes that only need this one feature. */
    public final BooleanSupplier when(S feature) {
        return () -> isOn(feature);
    }

    /** Whether its own switch is on, even if its parent is off or the server has to restart first. */
    public final boolean isSwitchedOn(S feature) {
        return this.switchedOn.contains(feature);
    }

    /** Whether it works after the next start. */
    private boolean isPlanned(S feature) {
        return isSwitchedOn(feature) && feature.parent().map(this::isPlanned).orElse(true);
    }

    final SwitchState stateOf(S feature) {
        boolean planned = isPlanned(feature);
        if (isOn(feature) != planned) {
            return planned ? SwitchState.ON_AFTER_RESTART : SwitchState.OFF_AFTER_RESTART;
        }
        if (planned) return SwitchState.ON;
        return isSwitchedOn(feature) ? SwitchState.WAITING : SwitchState.OFF;
    }
    // endregion

    // region Changes
    /**
     * Runs {@code change} on the global region each time the feature starts (true) or stops (false) working. Never for one
     * that needs a restart.
     */
    public final void onChange(S feature, Consumer<Boolean> change) {
        this.listeners
                .computeIfAbsent(feature, key -> new CopyOnWriteArrayList<>())
                .add(change);
    }

    /**
     * Saves a switch and applies it. On the global region.
     *
     * @return false if it already was like this
     */
    public final boolean set(S feature, boolean on) {
        if (isSwitchedOn(feature) == on) return false;
        Map<S, Boolean> before = working();
        Set<S> switches = EnumSet.noneOf(this.type);
        switches.addAll(this.switchedOn);
        if (on) switches.add(feature);
        else switches.remove(feature);
        this.store.set(feature, on);
        this.switchedOn = switches;
        working().forEach((changed, works) -> {
            if (before.get(changed).equals(works)) return;
            this.listeners.getOrDefault(changed, List.of()).forEach(change -> change.accept(works));
        });
        return true;
    }

    private Map<S, Boolean> working() {
        Map<S, Boolean> working = new EnumMap<>(this.type);
        for (S feature : all()) working.put(feature, isOn(feature));
        return working;
    }
    // endregion
}
