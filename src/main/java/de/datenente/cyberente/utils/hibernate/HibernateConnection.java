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
package de.datenente.cyberente.utils.hibernate;

import de.datenente.cyberente.hibernate.LegacyTables;
import de.datenente.cyberente.hibernate.ScopeMoves;
import java.sql.SQLNonTransientConnectionException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import lombok.Getter;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.TransactionException;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.BootstrapServiceRegistry;
import org.hibernate.boot.registry.BootstrapServiceRegistryBuilder;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.SchemaToolingSettings;
import org.hibernate.exception.JDBCConnectionException;

/**
 * Owns the Hibernate {@link SessionFactory} and its lifecycle.
 *
 * <p>Thread-safety: configuration, {@link #connect} and {@link #close()} are synchronized on
 * this instance; the current factory is published through a volatile field so worker threads can
 * open sessions without locking. Once {@link #close()} was called the connection never reconnects.
 *
 * <p>{@link #openSession()} never returns null and never reconnects inline (that would block every
 * waiting worker for the connect timeout); reconnecting is the job of the watchdog in
 * {@code Databases}.
 */
public class HibernateConnection {

    @Getter
    final Logger logger;

    // guarded by this
    final Set<Class<?>> annotatedClasses = new LinkedHashSet<>();

    /** Table name to what is taken over from its {@code old_} table, right after the rename (ADR-074). */
    private final Map<String, Consumer<Session>> carryOvers = new ConcurrentHashMap<>();

    /** Copies rows when a key of the data changed; null for connections without such data. */
    private volatile ScopeMoves scopeMoves;

    /** Renamed by this connection, nothing taken over yet. */
    private final Set<String> renamedOld = ConcurrentHashMap.newKeySet();

    StandardServiceRegistry serviceRegistry;

    volatile SessionFactory sessionFactory;

    @Getter
    volatile boolean closed;

    /** Finds the entities. */
    private final ClassLoader classLoader;

    public HibernateConnection(final Logger logger) {
        this(logger, HibernateConnection.class.getClassLoader());
    }

    /** @param classLoader the one of the plugin the entities belong to */
    public HibernateConnection(final Logger logger, final ClassLoader classLoader) {
        this.logger = logger;
        this.classLoader = classLoader;
    }

    /**
     * What to take over from a table from before ADR-074, once: in the same start in which it was renamed to
     * {@code old_<table>} and the new one was made. Right away if that has happened already, else after the connect.
     */
    public void carryOver(final String table, final Consumer<Session> work) {
        this.carryOvers.put(table, work);
        if (this.isConnected()) this.carryOver();
    }

    /** Copies the rows of {@link de.datenente.cyberente.hibernate.DataOf} entities after a change of the keys. */
    public void setScopeMoves(final ScopeMoves scopeMoves) {
        this.scopeMoves = scopeMoves;
    }

    /** Registers an entity. Must be called before the first connect; used again on every reconnect. */
    public synchronized HibernateConnection addAnnotatedClass(final Class<?> annotatedClass) {
        if (annotatedClass != null) {
            this.annotatedClasses.add(annotatedClass);
        }
        return this;
    }

    /**
     * Tears down the current factory (if any) and builds a fresh one on the given connections
     * from the registered entities.
     *
     * @param dataSource the shared connections, stays open when this one closes
     * @param showSql also writes every statement to the log
     * @return true if the new connection answers a test query; false if connecting failed or the
     *     connection was already closed
     */
    public synchronized boolean connect(final DataSource dataSource, final boolean showSql) {
        if (this.closed) {
            this.logger.fine("Database connection is closed, not connecting.");
            return false;
        }

        this.shutdownFactory();
        try {
            // Hibernate lives in CyberEnte-Core and cannot see the classes of a Paper plugin (own
            // classloader): hand it that one, so it finds the entities
            final BootstrapServiceRegistry bootstrapRegistry = new BootstrapServiceRegistryBuilder()
                    .applyClassLoader(this.classLoader)
                    .build();
            final StandardServiceRegistryBuilder registryBuilder =
                    new StandardServiceRegistryBuilder(bootstrapRegistry);
            registryBuilder.applySetting(JdbcSettings.JAKARTA_NON_JTA_DATASOURCE, dataSource);
            // Intentional: schema "update" keeps the tables in sync with the entities. Good enough for these
            // small plugins; a bigger schema would need real migrations (Flyway/Liquibase).
            registryBuilder.applySetting(SchemaToolingSettings.JAKARTA_HBM2DDL_DATABASE_ACTION, "UPDATE");
            registryBuilder.applySetting(JdbcSettings.SHOW_SQL, showSql);
            registryBuilder.applySetting(JdbcSettings.FORMAT_SQL, showSql);
            this.serviceRegistry = registryBuilder.build();

            final Set<String> renamed = LegacyTables.renameOld(dataSource, this.annotatedClasses, this.logger);
            final MetadataSources metadataSources = new MetadataSources(this.serviceRegistry);
            this.annotatedClasses.forEach(metadataSources::addAnnotatedClass);

            this.sessionFactory = metadataSources.buildMetadata().buildSessionFactory();
            final boolean connected = this.test();
            this.renamedOld.addAll(renamed);
            if (connected) this.carryOver();
            final ScopeMoves moves = this.scopeMoves;
            if (connected && moves != null) moves.run(dataSource, this.annotatedClasses);
            return connected;
        } catch (Exception ex) {
            this.logger.log(Level.WARNING, "Failed to connect to database: " + ex.getMessage(), ex);
            this.shutdownFactory();
            return false;
        }
    }

    private void carryOver() {
        for (final String table : List.copyOf(this.renamedOld)) {
            final Consumer<Session> work = this.carryOvers.get(table);
            // Only once, also if two threads get here
            if (work == null || !this.renamedOld.remove(table)) continue;
            try {
                this.inTransaction(work);
                this.logger.info("Took over the rows of " + LegacyTables.old(table) + " into " + table + " (ADR-074).");
            } catch (RuntimeException ex) {
                this.logger.log(
                        Level.SEVERE,
                        "Could not take over the rows of " + LegacyTables.old(table) + " into " + table
                                + ". They are still there; copy them by hand.",
                        ex);
            }
        }
    }

    public boolean isConnected() {
        final SessionFactory factory = this.sessionFactory;
        return !this.closed && factory != null && factory.isOpen();
    }

    /**
     * Opens a new session. The caller must close it.
     *
     * @throws DatabaseUnavailableException if there is no open connection
     */
    public Session openSession() {
        if (this.closed) {
            throw new DatabaseUnavailableException("Database connection is closed.");
        }
        final SessionFactory factory = this.sessionFactory;
        if (factory == null || !factory.isOpen()) {
            throw new DatabaseUnavailableException("Database is not connected.");
        }
        try {
            return factory.openSession();
        } catch (Exception ex) {
            throw new DatabaseUnavailableException("Could not open database session.", ex);
        }
    }

    /**
     * Runs {@code work} inside a transaction (execute-around): opens a session, begins a
     * transaction, commits on success, rolls back and rethrows on failure, always closes the session.
     *
     * @throws DatabaseUnavailableException if there is no connection or it broke during the work
     */
    public <T> T fromTransaction(final Function<Session, T> work) {
        try (final Session session = this.openSession()) {
            final Transaction transaction = session.beginTransaction();
            try {
                final T result = work.apply(session);
                transaction.commit();
                return result;
            } catch (Throwable throwable) {
                this.rollbackQuietly(transaction, throwable);
                throw throwable;
            }
        } catch (JDBCConnectionException ex) {
            throw new DatabaseUnavailableException("Database connection failed: " + ex.getMessage(), ex);
        } catch (TransactionException ex) {
            // A connection that broke while it was idle already fails on begin
            if (!(ex.getCause() instanceof SQLNonTransientConnectionException)) throw ex;
            throw new DatabaseUnavailableException("Database connection failed: " + ex.getMessage(), ex);
        }
    }

    /** Like {@link #fromTransaction(Function)} without a result. */
    public void inTransaction(final Consumer<Session> work) {
        this.fromTransaction(session -> {
            work.accept(session);
            return null;
        });
    }

    void rollbackQuietly(final Transaction transaction, final Throwable cause) {
        try {
            if (transaction.isActive()) {
                transaction.rollback();
            }
        } catch (Exception rollbackEx) {
            cause.addSuppressed(rollbackEx);
        }
    }

    public boolean test() {
        final SessionFactory factory = this.sessionFactory;
        if (this.closed || factory == null || !factory.isOpen()) {
            return false;
        }

        try (final Session session = factory.openSession()) {
            final Object result =
                    session.createNativeQuery("SELECT 1", Object.class).getSingleResult();
            return result != null;
        } catch (Exception ex) {
            this.logger.log(Level.WARNING, "MySQL connection test failed: " + ex.getMessage());
            return false;
        }
    }

    /** Until the next {@link #connect} all work fails with a {@link DatabaseUnavailableException}. */
    public synchronized void disconnect() {
        this.shutdownFactory();
    }

    /** Closes the connection for good. Afterwards {@link #connect} is a no-op. */
    public synchronized void close() {
        this.closed = true;
        this.shutdownFactory();
    }

    // guarded by this
    void shutdownFactory() {
        final SessionFactory factory = this.sessionFactory;
        this.sessionFactory = null;
        if (factory != null) {
            try {
                if (factory.isOpen()) {
                    factory.close();
                }
            } catch (Exception ex) {
                this.logger.log(Level.WARNING, "Error closing SessionFactory", ex);
            }
        }

        if (this.serviceRegistry != null) {
            try {
                StandardServiceRegistryBuilder.destroy(this.serviceRegistry);
            } catch (Exception ex) {
                this.logger.log(Level.WARNING, "Error destroying ServiceRegistry", ex);
            }
            this.serviceRegistry = null;
        }
    }
}
