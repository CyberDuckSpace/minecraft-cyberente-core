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
package de.datenente.cyberente.hibernate.database;

import de.datenente.cyberente.hibernate.mappings.SQLPlayer;
import de.datenente.cyberente.hibernate.mappings.SQLPlayerStats;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import de.datenente.cyberente.utils.hibernate.HibernateDatabase;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import lombok.Getter;
import org.hibernate.Session;

@Getter
public class PlayerDatabase implements HibernateDatabase {
    private static final String SCOPE = "scope";
    private static final String UUID_PARAMETER = "uuid";

    final HibernateConnection hibernateConnection;
    final Executor executor;
    /** Key of the playtime and deaths of this server (ADR-074). */
    final String statsScope;

    /** @param statsScope key of the playtime and deaths of this server, from {@code DataScopes} */
    public PlayerDatabase(
            final HibernateConnection hibernateConnection, final Executor executor, final String statsScope) {
        this.hibernateConnection = hibernateConnection;
        this.executor = executor;
        this.statsScope = statsScope;
        this.getHibernateConnection().addAnnotatedClass(SQLPlayer.class);
        this.getHibernateConnection().addAnnotatedClass(SQLPlayerStats.class);
    }

    /**
     * Join: updates name and lastJoin with a single UPDATE; only if no row was touched (first join)
     * the player is inserted. No read-modify-write, no second save.
     */
    public CompletableFuture<Void> createOrUpdate(final UUID uuid, final String name) {
        final Instant now = Instant.now();
        return this.supplyAsync("create or update player", session -> {
            final int updated = session.createMutationQuery(
                            "update SQLPlayer p set p.name = :name, p.lastJoin = :now, p.updated = :updated"
                                    + " where p.uuid = :uuid")
                    .setParameter("name", name)
                    .setParameter("now", now)
                    .setParameter("updated", LocalDateTime.now())
                    .setParameter("uuid", uuid.toString())
                    .executeUpdate();
            if (updated == 0) {
                final SQLPlayer sqlPlayer = new SQLPlayer(uuid.toString(), name);
                sqlPlayer.setLastJoin(now);
                session.persist(sqlPlayer);
            }
            return null;
        });
    }

    public CompletableFuture<Integer> updateLastLeave(final UUID uuid) {
        final Instant now = Instant.now();
        return this.supplyAsync(
                "update last leave",
                session -> session.createMutationQuery(
                                "update SQLPlayer p set p.lastLeave = :now, p.updated = :updated where p.uuid = :uuid")
                        .setParameter("now", now)
                        .setParameter("updated", LocalDateTime.now())
                        .setParameter("uuid", uuid.toString())
                        .executeUpdate());
    }

    /** One more death on this server or group. */
    public CompletableFuture<Integer> incrementDeaths(final UUID uuid) {
        return this.supplyAsync(
                "increment deaths",
                session -> session.createNativeMutationQuery("INSERT INTO player_stats (scope, playerUuid, playtime,"
                                + " deaths) VALUES (:scope, :uuid, 0, 1) ON DUPLICATE KEY UPDATE deaths = deaths + 1")
                        .setParameter(SCOPE, this.statsScope)
                        .setParameter(UUID_PARAMETER, uuid.toString())
                        .executeUpdate());
    }

    /** Adds {@code minutes} to the playtime on this server or group of all given players, in one transaction. */
    public CompletableFuture<Integer> addPlaytime(final Collection<UUID> uuids, final long minutes) {
        if (uuids.isEmpty()) return CompletableFuture.completedFuture(0);
        return this.supplyAsync("add playtime", session -> {
            int changed = 0;
            for (final UUID uuid : uuids) {
                changed += session.createNativeMutationQuery("INSERT INTO player_stats (scope, playerUuid, playtime,"
                                + " deaths) VALUES (:scope, :uuid, :minutes, 0)"
                                + " ON DUPLICATE KEY UPDATE playtime = playtime + :minutes")
                        .setParameter(SCOPE, this.statsScope)
                        .setParameter(UUID_PARAMETER, uuid.toString())
                        .setParameter("minutes", minutes)
                        .executeUpdate();
            }
            return changed;
        });
    }

    /** Playtime and deaths here and on all servers; {@link PlayerStats#NONE} for a player without any. */
    public CompletableFuture<PlayerStats> getStats(final UUID uuid) {
        return this.supplyAsync("get player stats", session -> {
            final Object[] row = session.createNativeQuery(
                            "SELECT COALESCE(SUM(IF(scope = :scope, playtime, 0)), 0),"
                                    + " COALESCE(SUM(IF(scope = :scope, deaths, 0)), 0),"
                                    + " COALESCE(SUM(playtime), 0), COALESCE(SUM(deaths), 0)"
                                    + " FROM player_stats WHERE playerUuid = :uuid",
                            Object[].class)
                    .setParameter(SCOPE, this.statsScope)
                    .setParameter(UUID_PARAMETER, uuid.toString())
                    .getSingleResult();
            return new PlayerStats(number(row[0]), number(row[1]), number(row[2]), number(row[3]));
        });
    }

    private static long number(final Object value) {
        return ((Number) value).longValue();
    }

    public CompletableFuture<Boolean> existPlayer(final String playerName) {
        return this.supplyAsync(
                "check if player exists",
                session -> !session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", playerName)
                        .setMaxResults(1)
                        .getResultList()
                        .isEmpty());
    }

    public CompletableFuture<List<SQLPlayer>> searchPlayer(
            final String playerName, final int firstResult, final int limit) {
        return this.supplyAsync(
                "search player",
                session -> session.createNamedQuery(SQLPlayer.HQL_GET_LIST_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", playerName + "%")
                        .setFirstResult(firstResult)
                        .setMaxResults(limit)
                        .getResultList());
    }

    /** With playtime and deaths of this server or group (ADR-074); a copy, changes are not saved. */
    public CompletableFuture<Optional<SQLPlayer>> getPlayer(final UUID uuid) {
        return this.supplyAsync(
                "get player by uuid",
                session -> findByUuid(session, uuid).map(player -> this.withStats(session, player)));
    }

    /** With playtime and deaths of this server or group (ADR-074); a copy, changes are not saved. */
    public CompletableFuture<Optional<SQLPlayer>> getPlayer(final String name) {
        return this.supplyAsync(
                "get player by name",
                session -> session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", name)
                        .setMaxResults(1)
                        .uniqueResultOptional()
                        .map(player -> this.withStats(session, player)));
    }

    /** The {@code limit} players with the most playtime on this server or group, most first. */
    public CompletableFuture<List<SQLPlayer>> topByPlaytime(final int limit) {
        return this.supplyAsync("load playtime top list", session -> this.top(session, "playtime", limit));
    }

    /** The {@code limit} players with the most deaths on this server or group, most first. */
    public CompletableFuture<List<SQLPlayer>> topByDeaths(final int limit) {
        return this.supplyAsync("load death top list", session -> this.top(session, "deaths", limit));
    }

    /** @param column a column of {@code player_stats}, never from outside */
    private List<SQLPlayer> top(final Session session, final String column, final int limit) {
        return session
                .createSelectionQuery(
                        "select p, s from SQLPlayer p join SQLPlayerStats s on s.playerUuid = p.uuid"
                                + " where s.scope = :scope and s." + column + " > 0"
                                + " order by s." + column + " desc, p.name",
                        Object[].class)
                .setParameter(SCOPE, this.statsScope)
                .setMaxResults(limit)
                .getResultList()
                .stream()
                .map(row -> copy(session, (SQLPlayer) row[0], (SQLPlayerStats) row[1]))
                .toList();
    }

    private SQLPlayer withStats(final Session session, final SQLPlayer player) {
        final SQLPlayerStats stats =
                session.find(SQLPlayerStats.class, new SQLPlayerStats.Key(this.statsScope, player.getUuid()));
        return copy(session, player, stats);
    }

    /** The columns of {@code players} are from before ADR-074 and stay as they are. */
    private static SQLPlayer copy(final Session session, final SQLPlayer player, final SQLPlayerStats stats) {
        session.detach(player);
        player.setPlaytime(stats == null ? 0L : stats.getPlaytime());
        player.setDeaths(stats == null ? 0L : stats.getDeaths());
        return player;
    }

    /** Number of players that ever joined. */
    public CompletableFuture<Long> countPlayers() {
        return this.supplyAsync(
                "count players",
                session -> session.createSelectionQuery("select count(p) from SQLPlayer p", Long.class)
                        .getSingleResult());
    }

    static Optional<SQLPlayer> findByUuid(final Session session, final UUID uuid) {
        return session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_UUID, SQLPlayer.class)
                .setParameter("uuid", uuid.toString())
                .setMaxResults(1)
                .uniqueResultOptional();
    }
}
