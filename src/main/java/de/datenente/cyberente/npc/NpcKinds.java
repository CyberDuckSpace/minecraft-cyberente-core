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
package de.datenente.cyberente.npc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** All kinds of NPCs by their id, one or two words. From any thread. */
final class NpcKinds {

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+( [a-z0-9_-]+)?");
    private static final int MAX_ID_WORDS = 2;

    private final Map<String, NpcKind> kinds = new ConcurrentSkipListMap<>();

    /**
     * What an admin has typed behind {@code /npc create}.
     *
     * @param typed the rest, maybe empty
     */
    record Choice(NpcKind kind, String typed) {}

    /** @throws IllegalArgumentException if the id is no word or there is a kind with it already */
    void add(NpcKind kind) {
        if (!ID.matcher(kind.id()).matches()) throw new IllegalArgumentException("No id of a kind: " + kind.id());
        if (this.kinds.putIfAbsent(kind.id(), kind) != null) {
            throw new IllegalArgumentException("There is a kind " + kind.id() + " already");
        }
    }

    Optional<NpcKind> find(String id) {
        return Optional.ofNullable(this.kinds.get(id));
    }

    List<String> ids() {
        return List.copyOf(this.kinds.keySet());
    }

    /** The longest id wins: {@code command admin} is never the command {@code admin} of the player. */
    Optional<Choice> parse(List<String> words) {
        for (int length = Math.min(MAX_ID_WORDS, words.size()); length > 0; length--) {
            String id = String.join(" ", words.subList(0, length)).toLowerCase(Locale.ROOT);
            NpcKind kind = this.kinds.get(id);
            if (kind != null) {
                return Optional.of(new Choice(kind, String.join(" ", words.subList(length, words.size()))));
            }
        }
        return Optional.empty();
    }

    /**
     * What fits to the last word.
     *
     * @param words the last one may be incomplete
     * @param allowed kinds that are shown
     */
    List<String> suggest(List<String> words, Predicate<NpcKind> allowed) {
        List<String> before = words.subList(0, words.size() - 1);
        String typed = words.getLast().toLowerCase(Locale.ROOT);
        List<String> found = new ArrayList<>(nextWords(before, allowed));
        if (!before.isEmpty()) {
            parse(before)
                    .filter(choice -> choice.typed().isEmpty() && allowed.test(choice.kind()))
                    .ifPresent(choice -> found.addAll(choice.kind().targets()));
        }
        return found.stream()
                .filter(word -> word.toLowerCase(Locale.ROOT).startsWith(typed))
                .toList();
    }

    /** The words of the ids that come after these. */
    private List<String> nextWords(List<String> before, Predicate<NpcKind> allowed) {
        return this.kinds.values().stream()
                .filter(allowed)
                .map(kind -> List.of(kind.id().split(" ")))
                .filter(id -> id.size() > before.size())
                .filter(id -> Stream.iterate(0, index -> index < before.size(), index -> index + 1)
                        .allMatch(index -> id.get(index).equalsIgnoreCase(before.get(index))))
                .map(id -> id.get(before.size()))
                .distinct()
                .toList();
    }
}
