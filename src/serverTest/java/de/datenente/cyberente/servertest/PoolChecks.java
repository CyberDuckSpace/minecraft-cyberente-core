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
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.PluginDatabase;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.hibernate.Session;

/** All plugins use the same connections to the database. */
final class PoolChecks {

    /** More than the pool may hold. */
    private static final int PARALLEL = 24;

    private static final int MAX_CONNECTIONS = 8;

    private final CoreServerTest test;
    private final Databases databases;

    PoolChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.databases = core.getDatabases();
    }

    void run() {
        this.test.check("all plugins share one pool", this::sharesOnePool);
        this.test.check("closing the database of a plugin leaves the others alone", this::closesOnlyItself);
        this.test.check("cut connections are replaced", this::replacesCutConnections);
    }

    private void sharesOnePool() throws Exception {
        List<PluginDatabase> plugins = new ArrayList<>();
        for (int i = 0; i < 4; i++) plugins.add(this.databases.openFor(this.test));
        List<CompletableFuture<?>> work = new ArrayList<>();
        for (int i = 0; i < PARALLEL; i++) {
            work.add(plugins.get(i % plugins.size())
                    .supplyAsync("wait", session -> number(session, "SELECT SLEEP(0.2)")));
        }
        for (CompletableFuture<?> one : work) CoreServerTest.await(one);
        long open = CoreServerTest.await(plugins.getFirst()
                .supplyAsync(
                        "count",
                        session -> number(
                                session, "SELECT COUNT(*) FROM information_schema.PROCESSLIST WHERE DB = DATABASE()")));
        plugins.forEach(PluginDatabase::close);
        CoreServerTest.isTrue(open <= MAX_CONNECTIONS, open + " connections");
    }

    private void closesOnlyItself() throws Exception {
        PluginDatabase closed = this.databases.openFor(this.test);
        PluginDatabase other = this.databases.openFor(this.test);
        closed.close();
        CoreServerTest.isTrue(
                closed.supplyAsync("read", session -> 1).isCompletedExceptionally(), "still works after closing");
        CoreServerTest.isTrue(
                CoreServerTest.await(other.supplyAsync("read", session -> number(session, "SELECT 1"))) == 1,
                "the other one is closed too");
        other.close();
        CoreServerTest.await(this.databases.getPlayerDatabase().getPlayer(UUID.randomUUID()));
    }

    private void replacesCutConnections() throws Exception {
        PluginDatabase database = this.databases.openFor(this.test);
        CoreServerTest.await(database.supplyAsync("cut the connections", session -> {
            List<Long> ids = session.createNativeQuery(
                            "SELECT ID FROM information_schema.PROCESSLIST WHERE DB = DATABASE()"
                                    + " AND ID <> CONNECTION_ID()",
                            Long.class)
                    .getResultList();
            ids.forEach(id -> session.createNativeMutationQuery("KILL " + id).executeUpdate());
            return ids.size();
        }));
        // HikariCP does not test a connection it used within the last half second
        Thread.sleep(1000);
        for (int i = 0; i < MAX_CONNECTIONS; i++) {
            CoreServerTest.await(database.supplyAsync("read", session -> number(session, "SELECT 1")));
        }
        database.close();
    }

    private static long number(Session session, String query) {
        return ((Number) session.createNativeQuery(query, Object.class).getSingleResult()).longValue();
    }
}
