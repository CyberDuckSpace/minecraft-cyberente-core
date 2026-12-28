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

import de.datenente.cyberente.network.Person;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** All friendships of all servers in memory, as last read from the database. Read from any thread. */
final class FriendBook {

    /** For somebody who is not known anymore; only after a change by hand. */
    private static final String NO_NAME = "?";

    /** The same relations twice, so they are found by both players. */
    private record Pages(Map<Pair, Relation> relations, Map<UUID, List<Relation>> ofPlayer) {}

    private final Map<UUID, FriendPlayer> players = new ConcurrentHashMap<>();
    private volatile Pages pages = new Pages(Map.of(), Map.of());

    // region Read
    /** By name, ignoring case. Of several the one who has it since last: the others have a new name by now. */
    Optional<Person> find(String name) {
        return this.players.values().stream()
                .filter(player -> player.name().equalsIgnoreCase(name))
                .max(Comparator.comparingLong(FriendPlayer::named))
                .map(FriendPlayer::person);
    }

    Person person(UUID player) {
        FriendPlayer known = this.players.get(player);
        return known == null ? new Person(player, NO_NAME) : known.person();
    }

    boolean has(UUID player, FriendSetting setting) {
        FriendPlayer known = this.players.get(player);
        return known == null || known.has(setting);
    }

    boolean areFriends(UUID one, UUID other) {
        Relation relation = this.pages.relations().get(Pair.of(one, other));
        return relation != null && relation.isFriendship();
    }

    /** By name. */
    List<Person> friendsOf(UUID player) {
        return others(player, relationsOf(player).filter(Relation::isFriendship))
                .sorted(Comparator.comparing(Person::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Who waits for an answer of the player, the newest first. */
    List<Person> requestsTo(UUID player) {
        return requests(player, relation -> relation.isRequestTo(player));
    }

    /** The same for those who came after {@code since}, in microseconds since 1970. */
    List<Person> requestsTo(UUID player, long since) {
        return requests(player, relation -> relation.isRequestTo(player) && relation.changed() > since);
    }

    /** Whose answer the player waits for, the newest first. */
    List<Person> requestsOf(UUID player) {
        return requests(player, relation -> relation.isRequestOf(player));
    }

    private List<Person> requests(UUID player, Predicate<Relation> condition) {
        return others(
                        player,
                        relationsOf(player)
                                .filter(condition)
                                .sorted(Comparator.comparingLong(Relation::changed)
                                        .reversed()))
                .toList();
    }

    private Stream<Relation> relationsOf(UUID player) {
        return this.pages.ofPlayer().getOrDefault(player, List.of()).stream();
    }

    private Stream<Person> others(UUID player, Stream<Relation> relations) {
        return relations.map(relation -> person(relation.pair().other(player)));
    }
    // endregion

    // region Write, one thread at a time
    void put(Collection<FriendPlayer> changed) {
        changed.forEach(player -> this.players.put(player.id(), player));
    }

    /** Replaces all relations. */
    List<RelationChange> replaceAll(Collection<Relation> current) {
        Set<Pair> pairs = new HashSet<>(this.pages.relations().keySet());
        current.forEach(relation -> pairs.add(relation.pair()));
        return replace(pairs, current);
    }

    /**
     * Replaces some relations.
     *
     * @param pairs those that were read again
     * @param current those of them where there is something
     */
    List<RelationChange> replace(Set<Pair> pairs, Collection<Relation> current) {
        Map<Pair, Relation> old = this.pages.relations();
        Map<Pair, Relation> relations = new HashMap<>(old);
        relations.keySet().removeAll(pairs);
        current.forEach(relation -> relations.put(relation.pair(), relation));
        Map<UUID, List<Relation>> ofPlayer = new HashMap<>();
        for (Relation relation : relations.values()) {
            ofPlayer.computeIfAbsent(relation.pair().first(), id -> new ArrayList<>())
                    .add(relation);
            ofPlayer.computeIfAbsent(relation.pair().second(), id -> new ArrayList<>())
                    .add(relation);
        }
        this.pages = new Pages(relations, ofPlayer);
        return pairs.stream()
                .map(pair -> new RelationChange(pair, old.get(pair), relations.get(pair)))
                .filter(change -> !Objects.equals(change.before(), change.after()))
                .toList();
    }
    // endregion
}
