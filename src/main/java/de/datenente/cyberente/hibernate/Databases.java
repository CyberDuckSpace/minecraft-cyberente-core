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
package de.datenente.cyberente.hibernate;

import de.datenente.cyberente.configuration.MySQLConfig;
import de.datenente.cyberente.hibernate.database.GroupInventoryDatabase;
import de.datenente.cyberente.hibernate.database.HomeDatabase;
import de.datenente.cyberente.hibernate.database.InventoryEditDatabase;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.serverdata.DataKind;
import de.datenente.cyberente.serverdata.DataScopes;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.plugin.Plugin;

/**
 * Owns the database connection, the repositories and the database executor.
 *
 * <p>Repository calls run on a dedicated, bounded executor owned by this class instead of
 * {@code TaskScheduler#runAsync}: the scheduler is shut down first in {@code onDisable}, which
 * would cancel/reject pending writes (e.g. lastLeave/playtime). Owning the executor lets
 * {@link #close()} drain queued work before the connection is closed, bounds parallel DB work
 * to the connection pool size and yields {@link java.util.concurrent.CompletableFuture}s directly.
 *
 * <p>All plugins share the threads and one {@link DatabasePool} per database (ADR-068).
 */
@Getter
public class Databases {

    static final int EXECUTOR_THREADS = 4;
    static final long SHUTDOWN_TIMEOUT_SECONDS = 5;
    /** Connection watchdog: first check after the delay, then every period. */
    static final Duration WATCHDOG_DELAY = Duration.ofSeconds(10);

    static final Duration WATCHDOG_PERIOD = Duration.ofSeconds(30);

    /** Databases of other plugins. */
    @Getter(AccessLevel.NONE)
    private final List<PluginDatabase> pluginDatabases = new CopyOnWriteArrayList<>();

    /** By name of the database: only one, unless {@code network.database} names another. */
    @Getter(AccessLevel.NONE)
    private final Map<String, DatabasePool> pools = new ConcurrentHashMap<>();

    final HibernateConnection hibernateConnection;
    final ExecutorService executor;
    TaskHandle databaseConnectTask;

    // All databases. Created up front so their entities are registered before the first connect.
    final PlayerDatabase playerDatabase;
    final HomeDatabase homeDatabase;
    final GroupInventoryDatabase groupInventoryDatabase;
    final InventoryEditDatabase inventoryEditDatabase;

    final Logger logger;
    final MySQLConfig mySQLConfig;
    final TaskScheduler scheduler;

    /** Shared by all connections: copies rows after a change of {@code sync}. */
    private final ScopeMoves scopeMoves;

    /**
     * @param scopes keys of the data of this server (ADR-074)
     * @param scopeMoves copies rows after a change of the keys
     */
    public Databases(
            Logger logger, MySQLConfig mySQLConfig, TaskScheduler scheduler, DataScopes scopes, ScopeMoves scopeMoves) {
        this.scopeMoves = scopeMoves;
        String inventoryScope = scopes.key(DataKind.INVENTORIES);
        this.logger = logger;
        this.mySQLConfig = mySQLConfig;
        this.scheduler = scheduler;
        this.hibernateConnection = new HibernateConnection(logger);
        this.hibernateConnection.setScopeMoves(scopeMoves);
        this.executor = Executors.newFixedThreadPool(EXECUTOR_THREADS, new DatabaseThreadFactory());
        this.playerDatabase = new PlayerDatabase(this.hibernateConnection, this.executor, scopes.key(DataKind.STATS));
        this.homeDatabase = new HomeDatabase(this.hibernateConnection, this.executor, scopes.key(DataKind.HOMES));
        this.groupInventoryDatabase = new GroupInventoryDatabase(this.hibernateConnection, inventoryScope);
        this.inventoryEditDatabase = new InventoryEditDatabase(this.hibernateConnection, inventoryScope);
    }

    public void openDatabaseConnection() {
        pool(this.mySQLConfig.getStorage().getDatabase()).add(this.hibernateConnection);
    }

    /**
     * Opens the database of {@code database.json} for a plugin that builds on this one. Tables are created and extended from
     * its entities; their names should start with the name of the plugin. Without a connection the work fails with a
     * {@code DatabaseUnavailableException} until the watchdog has reached the database. Blocks until connected or failed.
     *
     * @param plugin has its own class loader, where the entities are
     * @param entities all entity classes the plugin uses, also those of this plugin
     */
    public PluginDatabase openFor(Plugin plugin, Class<?>... entities) {
        return open(this.mySQLConfig.getStorage().getDatabase(), plugin, entities);
    }

    /**
     * Like {@link #openFor}, for data that several servers share (money, server list): another database on the same
     * MariaDB. Homes, flags and inventories must stay in the own one, two servers would overwrite each other there.
     *
     * @param sharedDatabase its name, blank for the own database (only one server)
     */
    public PluginDatabase openShared(String sharedDatabase, Plugin plugin, Class<?>... entities) {
        String own = this.mySQLConfig.getStorage().getDatabase();
        return open(sharedDatabase.isBlank() ? own : sharedDatabase, plugin, entities);
    }

    private PluginDatabase open(String name, Plugin plugin, Class<?>... entities) {
        HibernateConnection connection =
                new HibernateConnection(plugin.getLogger(), plugin.getClass().getClassLoader());
        for (Class<?> entity : entities) connection.addAnnotatedClass(entity);
        connection.setScopeMoves(this.scopeMoves);
        PluginDatabase database = new PluginDatabase(connection, new SharedExecutor(this.executor));
        pool(name).add(connection);
        this.pluginDatabases.add(database);
        return database;
    }

    private DatabasePool pool(String database) {
        return this.pools.computeIfAbsent(
                database, name -> new DatabasePool(this.logger, this.mySQLConfig.getStorage(), name));
    }

    public void startDatabaseConnectTask() {
        if (this.databaseConnectTask != null && !this.databaseConnectTask.isCancelled()) {
            this.databaseConnectTask.cancel();
        }

        this.databaseConnectTask = this.scheduler.runAsyncTimer(
                handle -> {
                    try {
                        if (this.hibernateConnection.isClosed()) {
                            handle.cancel();
                            return;
                        }
                        this.pluginDatabases.removeIf(
                                database -> database.getHibernateConnection().isClosed());
                        this.pools.values().forEach(DatabasePool::check);
                    } catch (RuntimeException ex) {
                        this.logger.log(
                                Level.WARNING, "Error in database connection check task: " + ex.getMessage(), ex);
                    }
                },
                WATCHDOG_DELAY,
                WATCHDOG_PERIOD);
    }

    /**
     * Stops the watchdog, lets queued database work finish (bounded by a timeout) and closes the
     * connection for good. Work submitted afterwards fails with a DatabaseUnavailableException,
     * and in-flight work can no longer trigger a reconnect.
     */
    public void close() {
        if (this.databaseConnectTask != null) {
            this.databaseConnectTask.cancel();
        }

        // Usually closed by their plugins already, which are disabled before this one
        this.pluginDatabases.forEach(PluginDatabase::close);
        close(this.executor, this.hibernateConnection);
        this.pools.values().forEach(DatabasePool::close);
    }

    static void close(ExecutorService executor, HibernateConnection connection) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                connection.getLogger().warning("Database tasks did not finish in time, cancelling them.");
                executor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        } finally {
            connection.close();
        }
    }

    static final class DatabaseThreadFactory implements ThreadFactory {
        final AtomicInteger counter = new AtomicInteger();

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "CyberEnte-DB-" + this.counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }
}
