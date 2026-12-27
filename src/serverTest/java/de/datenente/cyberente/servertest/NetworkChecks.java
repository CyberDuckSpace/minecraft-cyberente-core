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
package de.datenente.cyberente.servertest;

import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.NetworkServer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.hibernate.Session;

/** The network with a second server that only exists in the database. */
final class NetworkChecks {

    private static final String OTHER = "other";
    private static final int SILENT_SECONDS = 20;

    private final CoreServerTest test;
    private final Network network;
    private final PluginDatabase database;
    private int number;

    NetworkChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.network = core.getNetwork();
        this.database = core.getDatabases().openShared(core.getCoreConfig().getSharedDatabase(), test);
    }

    void run() {
        this.test.check("this server is in the network", () -> {
            CoreServerTest.eventually(this.network::isReady, "not connected");
            CoreServerTest.isTrue(find("test").orElseThrow().online(), "offline");
        });
        this.test.check(
                "/server is there",
                () -> CoreServerTest.isTrue(
                        this.test.getServer().getCommandMap().getCommand("server") != null, "no command"));
        this.test.check("another server comes and goes", () -> {
            sql("INSERT INTO network_servers (name, instance, host, port, bedrockHost, bedrockPort, acceptsTransfers,"
                    + " onlinePlayers, maxPlayers, players, running, lastSeen) VALUES ('" + OTHER + "', 'x', 'h', 1,"
                    + " 'h', 1, TRUE, 1, 5, '{\"" + UUID.randomUUID() + "\": \"Anna\"}', TRUE, UTC_TIMESTAMP(3))");
            CoreServerTest.eventually(
                    () -> find(OTHER).filter(NetworkServer::online).isPresent(), "not online");
            CoreServerTest.isTrue(find(OTHER).orElseThrow().players().containsValue("Anna"), "no player");
            sql("UPDATE network_servers SET lastSeen = UTC_TIMESTAMP(3) - INTERVAL " + SILENT_SECONDS
                    + " SECOND WHERE name = '" + OTHER + "'");
            CoreServerTest.eventually(
                    () -> find(OTHER).filter(server -> !server.online()).isPresent(), "still online");
            CoreServerTest.isTrue(find(OTHER).orElseThrow().players().isEmpty(), "still has players");
        });
        this.test.check("a message that is committed late arrives once", this::readsLateMessage);
    }

    private void readsLateMessage() throws Exception {
        CountDownLatch written = new CountDownLatch(1);
        CountDownLatch overtaken = new CountDownLatch(1);
        CompletableFuture<Integer> late = this.database.supplyAsync("write late", session -> {
            int rows = insert(session, "late-message");
            written.countDown();
            waitFor(overtaken);
            return rows;
        });
        CoreServerTest.isTrue(written.await(10, TimeUnit.SECONDS), "not written");
        CoreServerTest.await(this.database.supplyAsync("write", session -> insert(session, "early-message")));
        CoreServerTest.eventually(() -> shown("early-message") == 1, "the second message is missing");
        overtaken.countDown();
        CoreServerTest.await(late);
        CoreServerTest.eventually(() -> shown("late-message") == 1, "the first message is missing");
        TimeUnit.SECONDS.sleep(2);
        CoreServerTest.isTrue(shown("late-message") == 1 && shown("early-message") == 1, "shown twice");
    }

    private int insert(Session session, String text) {
        return session.createNativeMutationQuery(
                        "INSERT INTO network_messages (server, instance, number, kind, content,"
                                + " created) VALUES ('" + OTHER + "', 'x', " + this.number++ + ", 'CHAT', '\"" + text
                                + "\"', UTC_TIMESTAMP(3))")
                .executeUpdate();
    }

    private static void waitFor(CountDownLatch latch) {
        try {
            latch.await(30, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    /** Messages of other servers are also in the console. */
    private static long shown(String text) throws IOException {
        try (var lines = Files.lines(Path.of("logs/latest.log"))) {
            return lines.filter(line -> line.contains(text)).count();
        }
    }

    private void sql(String statement) throws Exception {
        CoreServerTest.await(this.database.supplyAsync(
                "prepare the check",
                session -> session.createNativeMutationQuery(statement).executeUpdate()));
    }

    private Optional<NetworkServer> find(String name) {
        return this.network.servers().stream()
                .filter(server -> server.name().equals(name))
                .findFirst();
    }
}
