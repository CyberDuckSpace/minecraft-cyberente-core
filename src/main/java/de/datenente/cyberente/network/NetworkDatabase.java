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
package de.datenente.cyberente.network;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.hibernate.Session;
import org.hibernate.query.MutationQuery;

/**
 * The tables {@code network_servers} and {@code network_messages}. All times are those of the database, so the clocks of
 * the servers do not matter. Everything runs in the transaction of the caller.
 */
final class NetworkDatabase {

    /** A server that has not reported for this long is offline and its name is free again. */
    static final Duration OFFLINE_AFTER = Duration.ofSeconds(15);

    /** Servers that are gone for good leave the list. */
    private static final int FORGET_SERVERS_DAYS = 30;

    /** Long enough for every server to read them; the newest one stays as the start for new servers. */
    private static final int KEEP_MESSAGES_MINUTES = 10;

    private static final String OFFLINE =
            "lastSeen < UTC_TIMESTAMP(3) - INTERVAL " + OFFLINE_AFTER.toSeconds() + " SECOND";

    private static final String REPORT = "UPDATE network_servers SET instance = :instance, serverId = :serverId,"
            + " sync = :sync, host = :host, port = :port,"
            + " bedrockHost = :bedrockHost, bedrockPort = :bedrockPort, acceptsTransfers = :acceptsTransfers,"
            + " onlinePlayers = :onlinePlayers, maxPlayers = :maxPlayers, players = :players, running = TRUE,"
            + " lastSeen = UTC_TIMESTAMP(3)"
            + " WHERE name = :name AND (instance = :instance OR running = FALSE OR " + OFFLINE + ")";

    private static final String ADD = "INSERT IGNORE INTO network_servers (name, instance, serverId, sync, host, port,"
            + " bedrockHost, bedrockPort, acceptsTransfers, onlinePlayers, maxPlayers, players, running, lastSeen)"
            + " VALUES (:name, :instance, '', '{}', '', 0, '', 0, FALSE, 0, 0, '{}', FALSE, UTC_TIMESTAMP(3))";

    private static final String STOP =
            "UPDATE network_servers SET running = FALSE, onlinePlayers = 0, players = '{}' WHERE name = :name"
                    + " AND instance = :instance";

    private static final String SERVERS = "SELECT name, host, port, bedrockHost, bedrockPort,"
            + " IF(acceptsTransfers, 1, 0), IF(running AND NOT " + OFFLINE
            + ", 1, 0), onlinePlayers, maxPlayers, players, serverId, sync"
            + " FROM network_servers ORDER BY name";

    private static final String READ = "SELECT id, server, kind, content,"
            + " TIMESTAMPDIFF(MICROSECOND, created, UTC_TIMESTAMP(3))"
            + " FROM network_messages WHERE id > :last OR id IN (:gaps) ORDER BY id LIMIT :limit";

    private static final Gson GSON = new Gson();
    private static final TypeToken<Map<UUID, String>> PLAYERS = new TypeToken<>() {};
    private static final TypeToken<Map<String, List<String>>> SYNC = new TypeToken<>() {};

    /** No message has it; {@code IN ()} is no valid SQL. */
    private static final long NO_ID = -1;

    private final NetworkSettings settings;
    private final String instance;

    /** @param instance a new one for every start */
    NetworkDatabase(NetworkSettings settings, String instance) {
        this.settings = settings;
        this.instance = instance;
    }

    // region Servers
    /** @return false if a running server with the same name is there */
    boolean report(Session session, LocalServer server) {
        if (update(session, server)) return true;
        session.createNativeMutationQuery(ADD)
                .setParameter("name", this.settings.server())
                .setParameter("instance", this.instance)
                .executeUpdate();
        return update(session, server);
    }

    private boolean update(Session session, LocalServer server) {
        return session.createNativeMutationQuery(REPORT)
                        .setParameter("instance", this.instance)
                        .setParameter("serverId", this.settings.serverId())
                        .setParameter("sync", GSON.toJson(this.settings.sync()))
                        .setParameter("host", this.settings.java().host())
                        .setParameter("port", this.settings.java().port())
                        .setParameter("bedrockHost", this.settings.bedrock().host())
                        .setParameter("bedrockPort", this.settings.bedrock().port())
                        .setParameter("acceptsTransfers", server.acceptsTransfers())
                        .setParameter("onlinePlayers", server.players().size())
                        .setParameter("maxPlayers", server.maxPlayers())
                        .setParameter("players", this.settings.playerList() ? GSON.toJson(server.players()) : "{}")
                        .setParameter("name", this.settings.server())
                        .executeUpdate()
                > 0;
    }

    /** After a clean stop the others need not wait until the report is too old. */
    void stop(Session session) {
        session.createNativeMutationQuery(STOP)
                .setParameter("name", this.settings.server())
                .setParameter("instance", this.instance)
                .executeUpdate();
    }

    List<NetworkServer> servers(Session session) {
        return session.createNativeQuery(SERVERS, Object[].class).getResultList().stream()
                .map(NetworkDatabase::server)
                .toList();
    }

    private static NetworkServer server(Object[] row) {
        boolean online = number(row[6]) != 0;
        return new NetworkServer(
                (String) row[0],
                (String) row[10],
                sync((String) row[11]),
                new ServerAddress((String) row[1], (int) number(row[2])),
                new ServerAddress((String) row[3], (int) number(row[4])),
                number(row[5]) != 0,
                online,
                online ? (int) number(row[7]) : 0,
                (int) number(row[8]),
                online ? players((String) row[9]) : Map.of());
    }

    private static Map<String, List<String>> sync(String json) {
        try {
            Map<String, List<String>> sync = GSON.fromJson(json, SYNC);
            return sync == null ? Map.of() : Map.copyOf(sync);
        } catch (JsonParseException ex) {
            return Map.of();
        }
    }

    private static Map<UUID, String> players(String json) {
        try {
            Map<UUID, String> players = GSON.fromJson(json, PLAYERS);
            return players == null ? Map.of() : Map.copyOf(players);
        } catch (JsonParseException ex) {
            return Map.of();
        }
    }
    // endregion

    // region Messages
    long lastMessage(Session session) {
        return number(session.createNativeQuery("SELECT COALESCE(MAX(id), 0) FROM network_messages", Object.class)
                .getSingleResult());
    }

    /** One statement for all, the database may be far away. A message that is already there stays as it is. */
    void send(Session session, List<Outbox.Entry> entries) {
        StringBuilder sql = new StringBuilder(
                "INSERT INTO network_messages (server, instance, number, kind, content, created) VALUES ");
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) sql.append(", ");
            sql.append("(:server, :instance, :number").append(i);
            sql.append(", :kind").append(i);
            sql.append(", :content").append(i);
            sql.append(", UTC_TIMESTAMP(3))");
        }
        sql.append(" ON DUPLICATE KEY UPDATE number = network_messages.number");
        MutationQuery query = session.createNativeMutationQuery(sql.toString())
                .setParameter("server", this.settings.server())
                .setParameter("instance", this.instance);
        for (int i = 0; i < entries.size(); i++) {
            Outbox.Entry entry = entries.get(i);
            query.setParameter("number" + i, entry.number());
            query.setParameter("kind" + i, entry.kind().name());
            query.setParameter("content" + i, entry.content());
        }
        query.executeUpdate();
    }

    /** Messages above {@code last} and those of {@code gaps}, lowest id first. */
    List<NetworkMessage> read(Session session, long last, Set<Long> gaps, int limit) {
        List<Long> ids = new ArrayList<>(gaps);
        if (ids.isEmpty()) ids.add(NO_ID);
        return session
                .createNativeQuery(READ, Object[].class)
                .setParameter("last", last)
                .setParameterList("gaps", ids)
                .setParameter("limit", limit)
                .getResultList()
                .stream()
                .map(row -> new NetworkMessage(
                        number(row[0]),
                        (String) row[1],
                        MessageKind.valueOf((String) row[2]),
                        (String) row[3],
                        Duration.of(number(row[4]), ChronoUnit.MICROS)))
                .toList();
    }
    // endregion

    /** @param last the newest message this server has read */
    void cleanUp(Session session, long last) {
        session.createNativeMutationQuery("DELETE FROM network_messages WHERE id < :last"
                        + " AND created < UTC_TIMESTAMP(3) - INTERVAL " + KEEP_MESSAGES_MINUTES + " MINUTE")
                .setParameter("last", last)
                .executeUpdate();
        session.createNativeMutationQuery("DELETE FROM network_servers WHERE lastSeen < UTC_TIMESTAMP(3) - INTERVAL "
                        + FORGET_SERVERS_DAYS + " DAY")
                .executeUpdate();
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
