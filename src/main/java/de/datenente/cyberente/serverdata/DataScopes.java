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
package de.datenente.cyberente.serverdata;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Under which key a kind of data is saved (ADR-074): the group from {@code network.server.sync}, or the id of this server
 * if it is in no group. Every plugin takes its key from here and never builds one itself.
 */
public final class DataScopes {

    /** Before the name of a group, so that it never looks like the id of a server. */
    static final String GROUP_PREFIX = "group:";

    private static final Pattern GROUP_NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    private final String serverId;
    private final Map<DataKind, String> groups;
    private final List<String> problems;

    private DataScopes(String serverId, Map<DataKind, String> groups, List<String> problems) {
        this.serverId = serverId;
        this.groups = groups;
        this.problems = List.copyOf(problems);
    }

    /**
     * @param serverId of this server
     * @param sync group → ids of kinds, as in the config; an unknown kind, a bad group name or a kind in a second group
     *     is left out and named in {@link #problems()}
     */
    public static DataScopes of(String serverId, Map<String, List<String>> sync) {
        Map<DataKind, String> groups = new EnumMap<>(DataKind.class);
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, List<String>> group : sync.entrySet()) {
            String name = group.getKey();
            if (name == null || !GROUP_NAME.matcher(name).matches()) {
                problems.add("group " + name + " is no name (A-Z, a-z, 0-9, _ and -, up to 32), left out");
                continue;
            }
            for (String id : group.getValue() == null ? List.<String>of() : group.getValue()) {
                Optional<DataKind> kind = DataKind.byId(id);
                if (kind.isEmpty()) {
                    problems.add("group " + name + ": " + id + " is no kind of data, left out");
                } else if (groups.containsKey(kind.get())) {
                    problems.add(id + " is in group " + groups.get(kind.get()) + " and " + name + ", using "
                            + groups.get(kind.get()));
                } else {
                    groups.put(kind.get(), name);
                }
            }
        }
        return new DataScopes(serverId, Collections.unmodifiableMap(groups), problems);
    }

    /** The key to save and load this kind of data with. */
    public String key(DataKind kind) {
        String group = this.groups.get(kind);
        return group == null ? this.serverId : GROUP_PREFIX + group;
    }

    /** The group of this kind, empty if only this server has it. */
    public Optional<String> group(DataKind kind) {
        return Optional.ofNullable(this.groups.get(kind));
    }

    public boolean isShared(DataKind kind) {
        return this.groups.containsKey(kind);
    }

    public String serverId() {
        return this.serverId;
    }

    /** What was wrong in {@code sync}, for the log. */
    public List<String> problems() {
        return this.problems;
    }
}
