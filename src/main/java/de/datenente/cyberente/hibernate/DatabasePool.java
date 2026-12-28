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

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import de.datenente.cyberente.configuration.mappings.MySQLObject;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * The connections to one database, shared by all plugins (ADR-068). Each plugin only adds its own
 * {@link HibernateConnection}; nobody but {@link Databases} closes the pool.
 */
final class DatabasePool {

    /** One for each thread of {@link Databases}, the rest for work on other threads and the watchdog. */
    static final int MAX_SIZE = Databases.EXECUTOR_THREADS + 4;

    /** Kept open while nothing happens. */
    private static final int MIN_IDLE = 1;

    private static final int TEST_SECONDS = 5;

    /** Named explicitly: DriverManager does not see the driver in the jar of a plugin ("No suitable driver"). */
    private static final String DRIVER = "org.mariadb.jdbc.Driver";

    private final Logger logger;
    private final MySQLObject settings;
    private final String database;

    // Guarded by this
    private final List<HibernateConnection> users = new ArrayList<>();
    private HikariDataSource dataSource;
    private boolean closed;

    DatabasePool(Logger logger, MySQLObject settings, String database) {
        this.logger = logger;
        this.settings = settings;
        this.database = database;
    }

    /** Connects {@code user} now or, if the database is down, with a later {@link #check}. Blocks until then. */
    synchronized void add(HibernateConnection user) {
        this.users.add(user);
        if (open() && connect(user)) return;
        user.getLogger().warning("Initial database connection failed. Background task will retry.");
    }

    /** The watchdog: notices a lost database and connects everybody again once it is back. */
    synchronized void check() {
        if (this.closed) return;
        this.users.removeIf(HibernateConnection::isClosed);
        if (this.dataSource != null && !answers()) {
            this.logger.warning("Database connection lost! Attempting to reconnect...");
            // Without a factory work fails at once instead of waiting for a connection
            this.users.forEach(HibernateConnection::disconnect);
            closeDataSource();
        }
        if (!open()) return;
        this.users.stream().filter(user -> !user.isConnected()).forEach(this::connect);
    }

    synchronized void close() {
        this.closed = true;
        closeDataSource();
    }

    private boolean connect(HibernateConnection user) {
        if (!user.connect(this.dataSource, this.settings.isShowSql())) return false;
        user.getLogger().info("Database connection established.");
        return true;
    }

    /** Fails fast if the database does not answer. */
    private boolean open() {
        if (this.closed) return false;
        if (this.dataSource != null) return true;
        try {
            this.dataSource = new HikariDataSource(hikariConfig());
            return true;
        } catch (RuntimeException ex) {
            this.logger.warning("Failed to connect to database: " + ex.getMessage());
            return false;
        }
    }

    private HikariConfig hikariConfig() {
        HikariConfig config = new HikariConfig();
        config.setPoolName("CyberEnte-" + this.database);
        config.setDriverClassName(DRIVER);
        config.setJdbcUrl("jdbc:mariadb://" + this.settings.getHost() + ":" + this.settings.getPort() + "/"
                + this.database + "?autoReconnect=true&connectTimeout=5000&socketTimeout=30000&tcpKeepAlive=true");
        config.setUsername(this.settings.getUsername());
        config.setPassword(this.settings.getPassword());
        config.setTransactionIsolation("TRANSACTION_READ_COMMITTED");
        config.setMaximumPoolSize(MAX_SIZE);
        config.setMinimumIdle(MIN_IDLE);
        return config;
    }

    private boolean answers() {
        try (Connection connection = this.dataSource.getConnection()) {
            return connection.isValid(TEST_SECONDS);
        } catch (SQLException ex) {
            this.logger.warning("Database connection test failed: " + ex.getMessage());
            return false;
        }
    }

    private void closeDataSource() {
        if (this.dataSource != null) this.dataSource.close();
        this.dataSource = null;
    }
}
