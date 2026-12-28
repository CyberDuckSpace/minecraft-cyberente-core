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
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.Session;
import org.hibernate.query.NativeQuery;
import org.jspecify.annotations.Nullable;

/**
 * The statements for the tables {@code friend_…}. All times are those of the database, so the clocks of the servers do not
 * matter. Everything runs in the transaction of the caller, who holds the {@link #lock} of all players he changes.
 */
final class FriendTables {

    static final Class<?>[] ENTITIES = {SQLFriendPlayer.class, SQLFriendRelation.class, SQLFriendEvent.class};

    /**
     * A line of {@code friend_players} with what only changes need.
     *
     * @param server where his friends think he is, empty = offline
     * @param leftAt in microseconds since 1970, 0 = never
     */
    record PlayerRow(FriendPlayer player, String server, long leftAt) {}

    /** Long enough for every server to read them. */
    private static final int KEEP_EVENTS_MINUTES = 10;

    private static final String NOW = "UTC_TIMESTAMP(3)";
    private static final String PLAYERS = "SELECT playerUuid, name, " + micros("named") + ", switchedOff, server, "
            + "COALESCE(" + micros("leftAt") + ", 0) FROM friend_players";
    private static final String RELATIONS =
            "SELECT firstUuid, secondUuid, state, requesterUuid, " + micros("changed") + " FROM friend_relations";
    private static final String OF_PAIR = " WHERE firstUuid = :first AND secondUuid = :second";
    private static final String IS_OVER = "(state = 'REQUESTED' AND changed < " + before(FriendRules.REQUEST_TIME)
            + ") OR (state IN ('DENIED', 'WITHDRAWN') AND changed < " + before(FriendRules.DENIED_TIME) + ")";

    /** No event has it; {@code IN ()} is no valid SQL. */
    private static final long NO_ID = -1;

    private static String micros(String column) {
        return "TIMESTAMPDIFF(MICROSECOND, '1970-01-01', " + column + ")";
    }

    private static String before(Duration duration) {
        return NOW + " - INTERVAL " + duration.toSeconds() + " SECOND";
    }

    // region Players
    List<FriendPlayer> allPlayers(Session session) {
        return players(session.createNativeQuery(PLAYERS, Object[].class));
    }

    List<FriendPlayer> players(Session session, Set<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        return players(session.createNativeQuery(PLAYERS + " WHERE playerUuid IN (:ids)", Object[].class)
                .setParameterList("ids", texts(ids)));
    }

    private static List<FriendPlayer> players(NativeQuery<Object[]> query) {
        return query.getResultList().stream().map(row -> player(row).player()).toList();
    }

    /** Holds back everybody else who wants to change something about this player until the transaction ends. */
    Optional<PlayerRow> lock(Session session, UUID player) {
        return lock(session, List.of(player)).stream().findFirst();
    }

    /** Always in the same order, so two servers do not wait for each other. */
    List<PlayerRow> lock(Session session, Collection<UUID> players) {
        return session
                .createNativeQuery(
                        PLAYERS + " WHERE playerUuid IN (:ids) ORDER BY playerUuid FOR UPDATE", Object[].class)
                .setParameterList("ids", texts(players))
                .getResultList()
                .stream()
                .map(FriendTables::player)
                .toList();
    }

    private static PlayerRow player(Object[] row) {
        FriendPlayer player = new FriendPlayer(
                UUID.fromString((String) row[0]), (String) row[1], number(row[2]), FriendSetting.fromText((String)
                        row[3]));
        return new PlayerRow(player, (String) row[4], number(row[5]));
    }

    void addPlayer(Session session, Person player) {
        session.createNativeMutationQuery("INSERT INTO friend_players (playerUuid, name, named, switchedOff, server)"
                        + " VALUES (:player, :name, " + NOW + ", '', '')")
                .setParameter("player", player.id().toString())
                .setParameter("name", player.name())
                .executeUpdate();
    }

    void rename(Session session, Person player) {
        session.createNativeMutationQuery(
                        "UPDATE friend_players SET name = :name, named = " + NOW + " WHERE playerUuid = :player")
                .setParameter("name", player.name())
                .setParameter("player", player.id().toString())
                .executeUpdate();
    }

    void setSwitchedOff(Session session, UUID player, Set<FriendSetting> off) {
        session.createNativeMutationQuery("UPDATE friend_players SET switchedOff = :off WHERE playerUuid = :player")
                .setParameter("off", FriendSetting.toText(off))
                .setParameter("player", player.toString())
                .executeUpdate();
    }

    void setServer(Session session, UUID player, String server) {
        session.createNativeMutationQuery("UPDATE friend_players SET server = :server WHERE playerUuid = :player")
                .setParameter("server", server)
                .setParameter("player", player.toString())
                .executeUpdate();
    }

    void setLeft(Session session, UUID player) {
        session.createNativeMutationQuery("UPDATE friend_players SET leftAt = " + NOW + " WHERE playerUuid = :player")
                .setParameter("player", player.toString())
                .executeUpdate();
    }

    /** Nobody is on this server anymore. */
    void clearServer(Session session, String server) {
        session.createNativeMutationQuery("UPDATE friend_players SET server = '' WHERE server = :server")
                .setParameter("server", server)
                .executeUpdate();
    }
    // endregion

    // region Relations
    List<Relation> allRelations(Session session) {
        return session.createNativeQuery(RELATIONS, Object[].class).getResultList().stream()
                .map(FriendTables::relation)
                .toList();
    }

    Optional<Relation> relation(Session session, Pair pair) {
        return ofPair(session.createNativeQuery(RELATIONS + OF_PAIR, Object[].class), pair).getResultList().stream()
                .findFirst()
                .map(FriendTables::relation);
    }

    /** How long it is like that. */
    Duration age(Session session, Relation relation) {
        long now = number(
                session.createNativeQuery("SELECT " + micros(NOW), Object.class).getSingleResult());
        return Duration.of(now - relation.changed(), ChronoUnit.MICROS);
    }

    private static Relation relation(Object[] row) {
        return new Relation(
                new Pair(UUID.fromString((String) row[0]), UUID.fromString((String) row[1])),
                RelationState.valueOf((String) row[2]),
                UUID.fromString((String) row[3]),
                number(row[4]));
    }

    private static <T> NativeQuery<T> ofPair(NativeQuery<T> query, Pair pair) {
        return query.setParameter("first", pair.first().toString())
                .setParameter("second", pair.second().toString());
    }

    void setRelation(Session session, Pair pair, RelationState state, UUID requester) {
        session.createNativeMutationQuery(
                        "REPLACE INTO friend_relations (firstUuid, secondUuid, state, requesterUuid, changed)"
                                + " VALUES (:first, :second, :state, :requester, " + NOW + ")")
                .setParameter("first", pair.first().toString())
                .setParameter("second", pair.second().toString())
                .setParameter("state", state.name())
                .setParameter("requester", requester.toString())
                .executeUpdate();
    }

    void removeRelation(Session session, Pair pair) {
        session.createNativeMutationQuery("DELETE FROM friend_relations" + OF_PAIR)
                .setParameter("first", pair.first().toString())
                .setParameter("second", pair.second().toString())
                .executeUpdate();
    }

    int countFriends(Session session, UUID player) {
        return count(session, "state = 'FRIENDS' AND (firstUuid = :player OR secondUuid = :player)", player);
    }

    int countRequestsOf(Session session, UUID player) {
        return count(
                session,
                "state = 'REQUESTED' AND requesterUuid = :player AND (firstUuid = :player OR secondUuid = :player)",
                player);
    }

    private static int count(Session session, String condition, UUID player) {
        return (int) number(
                session.createNativeQuery("SELECT COUNT(*) FROM friend_relations WHERE " + condition, Object.class)
                        .setParameter("player", player.toString())
                        .getSingleResult());
    }

    /** Requests nobody has answered for long, and answers nobody needs anymore. Holds them back from others. */
    List<Relation> lockOld(Session session) {
        return session
                .createNativeQuery(RELATIONS + " WHERE " + IS_OVER + " FOR UPDATE", Object[].class)
                .getResultList()
                .stream()
                .map(FriendTables::relation)
                .toList();
    }
    // endregion

    // region Events
    void addEvent(Session session, FriendEventKind kind, UUID actor, @Nullable UUID target) {
        session.createNativeMutationQuery("INSERT INTO friend_events (kind, actorUuid, targetUuid, created)"
                        + " VALUES (:kind, :actor, :target, " + NOW + ")")
                .setParameter("kind", kind.name())
                .setParameter("actor", actor.toString())
                .setParameter("target", target == null ? null : target.toString(), String.class)
                .executeUpdate();
    }

    long lastEvent(Session session) {
        return number(session.createNativeQuery("SELECT COALESCE(MAX(id), 0) FROM friend_events", Object.class)
                .getSingleResult());
    }

    /** Events above {@code last} and those of {@code gaps}, lowest id first. */
    List<FriendEvent> events(Session session, long last, Set<Long> gaps, int limit) {
        return session
                .createNativeQuery(
                        "SELECT id, kind, actorUuid, targetUuid, TIMESTAMPDIFF(MICROSECOND, created, " + NOW + ")"
                                + " FROM friend_events WHERE id > :last OR id IN (:gaps) ORDER BY id LIMIT :limit",
                        Object[].class)
                .setParameter("last", last)
                .setParameterList("gaps", gaps.isEmpty() ? List.of(NO_ID) : new ArrayList<>(gaps))
                .setParameter("limit", limit)
                .getResultList()
                .stream()
                .map(row -> new FriendEvent(
                        number(row[0]),
                        FriendEventKind.parse((String) row[1]).orElse(null),
                        UUID.fromString((String) row[2]),
                        row[3] == null ? null : UUID.fromString((String) row[3]),
                        Duration.of(number(row[4]), ChronoUnit.MICROS)))
                .toList();
    }

    /** @param last the newest event this server has read; it stays as the start for new servers */
    void removeOldEvents(Session session, long last) {
        session.createNativeMutationQuery("DELETE FROM friend_events WHERE id < :last AND created < " + NOW
                        + " - INTERVAL " + KEEP_EVENTS_MINUTES + " MINUTE")
                .setParameter("last", last)
                .executeUpdate();
    }
    // endregion

    private static List<String> texts(Collection<UUID> ids) {
        return ids.stream().map(UUID::toString).toList();
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
