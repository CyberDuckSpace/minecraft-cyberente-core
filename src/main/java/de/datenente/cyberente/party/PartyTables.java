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

import de.datenente.cyberente.network.Person;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.Session;
import org.hibernate.query.MutationQuery;
import org.hibernate.query.NativeQuery;
import org.jspecify.annotations.Nullable;

/**
 * The statements for the tables {@code party_…}. All times are those of the database, so the clocks of the servers do not
 * matter. Everything runs in the transaction of the caller, who holds the {@link #lock} of a party while changing it.
 */
final class PartyTables {

    static final Class<?>[] ENTITIES = {SQLParty.class, SQLPartyMember.class, SQLPartyInvite.class, SQLPartyEvent.class
    };

    /** Long enough for every server to read them. */
    private static final int KEEP_EVENTS_MINUTES = 10;

    private static final String NOW = "UTC_TIMESTAMP(3)";

    private static final String INVITE_IS_OVER =
            "created <= " + NOW + " - INTERVAL " + PartyRules.INVITE_TIME.toSeconds() + " SECOND";

    private static final String OFFLINE =
            "lastSeen < " + NOW + " - INTERVAL " + PartyRules.OFFLINE_TIME.toSeconds() + " SECOND";

    private static final String EVENTS = "SELECT id, partyId, kind, actorUuid, actorName, targetUuid, targetName, text,"
            + " TIMESTAMPDIFF(MICROSECOND, created, " + NOW + "), IF(scope = :scope, 1, 0)"
            + " FROM party_events WHERE id > :last OR id IN (:gaps) ORDER BY id LIMIT :limit";

    /** No event has it; {@code IN ()} is no valid SQL. */
    private static final long NO_ID = -1;

    private static final String SCOPE = "scope";

    /** Server or group whose parties these are (ADR-074). */
    private final String scope;

    PartyTables(String scope) {
        this.scope = scope;
    }

    // region Read
    /** Holds back everybody else who wants to change this party until the transaction ends. */
    Optional<PartyState> lock(Session session, UUID party) {
        boolean exists = !session.createNativeQuery(
                        "SELECT id FROM party_parties WHERE id = :party FOR UPDATE", String.class)
                .setParameter("party", party.toString())
                .getResultList()
                .isEmpty();
        return exists ? read(session, Set.of(party)).stream().findFirst() : Optional.empty();
    }

    Optional<UUID> partyOf(Session session, UUID player) {
        return session
                .createNativeQuery(
                        "SELECT partyId FROM party_members WHERE scope = :scope AND playerUuid = :player", String.class)
                .setParameter(SCOPE, this.scope)
                .setParameter("player", player.toString())
                .getResultList()
                .stream()
                .findFirst()
                .map(UUID::fromString);
    }

    /** Members of the party the player is in, 0 without one. */
    int partySizeOf(Session session, UUID player) {
        return (int) number(session.createNativeQuery(
                        "SELECT COUNT(*) FROM party_members m JOIN party_members p ON p.partyId = m.partyId"
                                + " WHERE p.scope = :scope AND p.playerUuid = :player",
                        Object.class)
                .setParameter(SCOPE, this.scope)
                .setParameter("player", player.toString())
                .getSingleResult());
    }

    List<PartyState> readAll(Session session) {
        return read(session, null);
    }

    /** @param ids null for all */
    List<PartyState> read(Session session, @Nullable Set<UUID> ids) {
        if (ids != null && ids.isEmpty()) return List.of();
        Map<UUID, List<PartyMember>> members = new HashMap<>();
        for (Object[] row : select(
                session,
                "SELECT partyId, playerUuid, name, role, IF(follows, 1, 0) FROM party_members",
                "partyId",
                " ORDER BY joined, playerUuid",
                ids)) {
            members.computeIfAbsent(UUID.fromString((String) row[0]), id -> new ArrayList<>())
                    .add(new PartyMember(
                            UUID.fromString((String) row[1]),
                            (String) row[2],
                            PartyRole.parse((String) row[3]),
                            number(row[4]) != 0));
        }
        Map<UUID, List<PartyInvite>> invites = invites(session, ids);
        List<PartyState> states = new ArrayList<>();
        for (Object[] row : select(session, "SELECT id, settings FROM party_parties", "id", "", ids)) {
            UUID id = UUID.fromString((String) row[0]);
            // Without members it was changed by hand; nobody can do anything with it
            if (!members.containsKey(id)) continue;
            Party party = new Party(id, members.get(id), PartySetting.fromText((String) row[1]));
            states.add(new PartyState(party, invites.getOrDefault(id, List.of())));
        }
        return states;
    }

    private Map<UUID, List<PartyInvite>> invites(Session session, @Nullable Set<UUID> ids) {
        long now = System.nanoTime();
        Map<UUID, List<PartyInvite>> invites = new HashMap<>();
        for (Object[] row : select(
                session,
                "SELECT partyId, playerUuid, playerName, inviterUuid, inviterName, IF(answered, 1, 0),"
                        + " TIMESTAMPDIFF(MICROSECOND, " + NOW + ", created) FROM party_invites",
                "partyId",
                " ORDER BY created",
                ids)) {
            Duration left = Duration.of(number(row[6]), ChronoUnit.MICROS).plus(PartyRules.INVITE_TIME);
            if (!left.isPositive()) continue;
            UUID party = UUID.fromString((String) row[0]);
            invites.computeIfAbsent(party, id -> new ArrayList<>())
                    .add(new PartyInvite(
                            party,
                            person(row[1], row[2]),
                            person(row[3], row[4]),
                            number(row[5]) != 0,
                            now + left.toNanos()));
        }
        return invites;
    }

    private List<Object[]> select(
            Session session, String select, String idColumn, String order, @Nullable Set<UUID> ids) {
        String where = " WHERE scope = :scope" + (ids == null ? "" : " AND " + idColumn + " IN (:ids)");
        NativeQuery<Object[]> query = session.createNativeQuery(select + where + order, Object[].class)
                .setParameter(SCOPE, this.scope);
        if (ids != null) query.setParameterList("ids", texts(ids));
        return query.getResultList();
    }
    // endregion

    // region Parties
    void addParty(Session session, UUID party) {
        session.createNativeMutationQuery(
                        "INSERT INTO party_parties (scope, id, settings, created) VALUES (:scope, :id, :settings, "
                                + NOW + ")")
                .setParameter(SCOPE, this.scope)
                .setParameter("id", party.toString())
                .setParameter("settings", PartySetting.toText(PartySetting.standard()))
                .executeUpdate();
    }

    void removeParty(Session session, UUID party) {
        for (String delete : List.of(
                "DELETE FROM party_invites WHERE partyId = :party",
                "DELETE FROM party_members WHERE partyId = :party",
                "DELETE FROM party_parties WHERE id = :party")) {
            session.createNativeMutationQuery(delete)
                    .setParameter("party", party.toString())
                    .executeUpdate();
        }
    }

    void setSettings(Session session, UUID party, Set<PartySetting> settings) {
        session.createNativeMutationQuery("UPDATE party_parties SET settings = :settings WHERE id = :party")
                .setParameter("settings", PartySetting.toText(settings))
                .setParameter("party", party.toString())
                .executeUpdate();
    }
    // endregion

    // region Members
    void addMember(Session session, UUID party, Person player, PartyRole role) {
        session.createNativeMutationQuery(
                        "INSERT INTO party_members (scope, playerUuid, partyId, name, role, follows, joined, lastSeen)"
                                + " VALUES (:scope, :player, :party, :name, :role, TRUE, " + NOW + ", " + NOW + ")")
                .setParameter(SCOPE, this.scope)
                .setParameter("player", player.id().toString())
                .setParameter("party", party.toString())
                .setParameter("name", player.name())
                .setParameter("role", role.name())
                .executeUpdate();
    }

    void removeMember(Session session, UUID player) {
        session.createNativeMutationQuery("DELETE FROM party_members WHERE scope = :scope AND playerUuid = :player")
                .setParameter(SCOPE, this.scope)
                .setParameter("player", player.toString())
                .executeUpdate();
    }

    void setRole(Session session, UUID player, PartyRole role) {
        session.createNativeMutationQuery(
                        "UPDATE party_members SET role = :role WHERE scope = :scope AND playerUuid = :player")
                .setParameter(SCOPE, this.scope)
                .setParameter("role", role.name())
                .setParameter("player", player.toString())
                .executeUpdate();
    }

    void setFollows(Session session, UUID player, boolean follows) {
        session.createNativeMutationQuery(
                        "UPDATE party_members SET follows = :follows WHERE scope = :scope AND playerUuid = :player")
                .setParameter(SCOPE, this.scope)
                .setParameter("follows", follows)
                .setParameter("player", player.toString())
                .executeUpdate();
    }

    /** These players are online somewhere; counts for their parties everywhere. */
    void seen(Session session, Collection<UUID> players) {
        if (players.isEmpty()) return;
        session.createNativeMutationQuery(
                        "UPDATE party_members SET lastSeen = " + NOW + " WHERE playerUuid IN (:players)")
                .setParameterList("players", texts(players))
                .executeUpdate();
    }

    /** Members of this party who were offline for too long. */
    Set<UUID> offline(Session session, UUID party) {
        return ids(session.createNativeQuery(
                        "SELECT playerUuid FROM party_members WHERE partyId = :party AND " + OFFLINE, String.class)
                .setParameter("party", party.toString()));
    }

    /** Parties with somebody who was offline for too long. */
    Set<UUID> partiesWithOffline(Session session) {
        return ids(session.createNativeQuery(
                        "SELECT DISTINCT partyId FROM party_members WHERE scope = :scope AND " + OFFLINE, String.class)
                .setParameter(SCOPE, this.scope));
    }
    // endregion

    // region Invitations
    /** Replaces an old one of the same player. */
    void addInvite(Session session, UUID party, Person player, Person inviter) {
        session.createNativeMutationQuery("REPLACE INTO party_invites"
                        + " (scope, partyId, playerUuid, playerName, inviterUuid, inviterName, answered, created)"
                        + " VALUES (:scope, :party, :player, :playerName, :inviter, :inviterName, FALSE, " + NOW + ")")
                .setParameter(SCOPE, this.scope)
                .setParameter("party", party.toString())
                .setParameter("player", player.id().toString())
                .setParameter("playerName", player.name())
                .setParameter("inviter", inviter.id().toString())
                .setParameter("inviterName", inviter.name())
                .executeUpdate();
    }

    void answerInvite(Session session, UUID party, UUID player) {
        ofInvite(
                        session,
                        "UPDATE party_invites SET answered = TRUE WHERE partyId = :party AND playerUuid = :player",
                        party,
                        player)
                .executeUpdate();
    }

    void removeInvite(Session session, UUID party, UUID player) {
        ofInvite(session, "DELETE FROM party_invites WHERE partyId = :party AND playerUuid = :player", party, player)
                .executeUpdate();
    }

    private static MutationQuery ofInvite(Session session, String sql, UUID party, UUID player) {
        return session.createNativeMutationQuery(sql)
                .setParameter("party", party.toString())
                .setParameter("player", player.toString());
    }

    Set<UUID> partiesWithOldInvites(Session session) {
        return ids(session.createNativeQuery(
                        "SELECT DISTINCT partyId FROM party_invites WHERE scope = :scope AND " + INVITE_IS_OVER,
                        String.class)
                .setParameter(SCOPE, this.scope));
    }

    /** @return those nobody has answered */
    List<PartyInvite> removeOldInvites(Session session, UUID party) {
        List<PartyInvite> unanswered = session
                .createNativeQuery(
                        "SELECT playerUuid, playerName, inviterUuid, inviterName FROM party_invites"
                                + " WHERE partyId = :party AND answered = FALSE AND " + INVITE_IS_OVER + " FOR UPDATE",
                        Object[].class)
                .setParameter("party", party.toString())
                .getResultList()
                .stream()
                .map(row -> new PartyInvite(party, person(row[0], row[1]), person(row[2], row[3]), false, 0))
                .toList();
        session.createNativeMutationQuery("DELETE FROM party_invites WHERE partyId = :party AND " + INVITE_IS_OVER)
                .setParameter("party", party.toString())
                .executeUpdate();
        return unanswered;
    }
    // endregion

    // region Events
    void addEvent(
            Session session,
            UUID party,
            PartyEventKind kind,
            @Nullable Person actor,
            @Nullable Person target,
            String text) {
        session.createNativeMutationQuery(
                        "INSERT INTO party_events (scope, partyId, kind, actorUuid, actorName, targetUuid, targetName,"
                                + " text, created) VALUES (:scope, :party, :kind, :actor, :actorName, :target,"
                                + " :targetName, :text, " + NOW + ")")
                .setParameter(SCOPE, this.scope)
                .setParameter("party", party.toString())
                .setParameter("kind", kind.name())
                .setParameter("actor", actor == null ? null : actor.id().toString(), String.class)
                .setParameter("actorName", actor == null ? null : actor.name(), String.class)
                .setParameter("target", target == null ? null : target.id().toString(), String.class)
                .setParameter("targetName", target == null ? null : target.name(), String.class)
                .setParameter("text", text)
                .executeUpdate();
    }

    long lastEvent(Session session) {
        return number(session.createNativeQuery("SELECT COALESCE(MAX(id), 0) FROM party_events", Object.class)
                .getSingleResult());
    }

    /** Events above {@code last} and those of {@code gaps}, lowest id first. */
    List<PartyEvent> events(Session session, long last, Set<Long> gaps, int limit) {
        return session
                .createNativeQuery(EVENTS, Object[].class)
                .setParameter(SCOPE, this.scope)
                .setParameter("last", last)
                .setParameterList("gaps", gaps.isEmpty() ? List.of(NO_ID) : List.copyOf(gaps))
                .setParameter("limit", limit)
                .getResultList()
                .stream()
                .map(row -> new PartyEvent(
                        number(row[0]),
                        UUID.fromString((String) row[1]),
                        PartyEventKind.parse((String) row[2]).orElse(null),
                        row[3] == null ? null : person(row[3], row[4]),
                        row[5] == null ? null : person(row[5], row[6]),
                        (String) row[7],
                        Duration.of(number(row[8]), ChronoUnit.MICROS),
                        number(row[9]) != 0))
                .toList();
    }

    /** @param last the newest event this server has read; it stays as the start for new servers */
    void removeOldEvents(Session session, long last) {
        session.createNativeMutationQuery("DELETE FROM party_events WHERE id < :last AND created < " + NOW
                        + " - INTERVAL " + KEEP_EVENTS_MINUTES + " MINUTE")
                .setParameter("last", last)
                .executeUpdate();
    }
    // endregion

    private static Person person(Object id, @Nullable Object name) {
        return new Person(UUID.fromString((String) id), name == null ? "?" : (String) name);
    }

    private static Set<UUID> ids(NativeQuery<String> query) {
        return Set.copyOf(query.getResultList().stream().map(UUID::fromString).toList());
    }

    private static List<String> texts(Collection<UUID> ids) {
        return ids.stream().map(UUID::toString).toList();
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
