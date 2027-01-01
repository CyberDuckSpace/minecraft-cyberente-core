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
package de.datenente.cyberente.modes;

import de.datenente.cyberente.inventories.GroupInventories;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Which world group belongs to which mode, as in {@code modes} of {@code worlds.json}. A group has one inventory, so it can
 * only be in one mode, and a world has no mode of its own that could say something else.
 *
 * @param problems what was wrong in the file, for the log
 */
record ModeGroups(Map<String, PlayMode> modes, List<String> problems) {

    static final ModeGroups NONE = new ModeGroups(Map.of(), List.of());

    /** @param config id of a mode → names of world groups; what is unusable is left out and named in {@link #problems} */
    static ModeGroups read(Map<String, List<String>> config) {
        Map<String, PlayMode> modes = new HashMap<>();
        List<String> problems = new ArrayList<>();
        config.forEach((id, groups) -> {
            if (!PlayMode.isId(id) || PlayMode.MAIN.id().equals(id)) {
                problems.add(id + " is no id of a mode (a-z, 0-9 and _, up to 24, not main), left out");
                return;
            }
            PlayMode mode = new PlayMode(id);
            for (String group : groups == null ? List.<String>of() : groups) {
                if (group == null || GroupInventories.DEFAULT_GROUP.equals(group)) {
                    problems.add(id + ": worlds without a group always belong to the main mode, left out");
                    continue;
                }
                PlayMode first = modes.putIfAbsent(group, mode);
                if (first != null && !first.equals(mode)) {
                    problems.add(
                            "world group " + group + " is in " + first.id() + " and " + id + ", using " + first.id());
                }
            }
        });
        return new ModeGroups(Map.copyOf(modes), List.copyOf(problems));
    }

    /** @param group null for a world without one */
    PlayMode of(@Nullable String group) {
        return group == null ? PlayMode.MAIN : this.modes.getOrDefault(group, PlayMode.MAIN);
    }
}
