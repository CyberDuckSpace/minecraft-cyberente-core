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
package de.datenente.cyberente.money;

import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.logging.Level;
import org.hibernate.Session;

/**
 * Runs transactions off the server threads and starts them again when servers got in each other's way. After a lost
 * connection nobody knows whether the commit arrived: such work is tried once more, so it has to be safe to repeat
 * (bookings are, by their key).
 */
final class MoneyTransactions {

    private static final int MAX_ATTEMPTS = 8;
    private static final int MAX_PAUSE_MILLIS = 40;

    /** Deadlock, lock wait timeout, row changed since it was read: MariaDB asks to start the transaction again. */
    private static final Set<Integer> TRY_AGAIN = Set.of(1213, 1205, 1020);

    private final PluginDatabase database;
    private final HibernateConnection connection;

    MoneyTransactions(PluginDatabase database) {
        this.database = database;
        this.connection = database.getHibernateConnection();
    }

    boolean isConnected() {
        return this.connection.isConnected();
    }

    <T> CompletableFuture<T> run(String action, Function<Session, T> work) {
        return run(action, work, refusal -> {
            throw refusal;
        });
    }

    /** @param onRefusal gives the answer when {@code work} threw a {@link Refusal} */
    <T> CompletableFuture<T> run(String action, Function<Session, T> work, Function<Refusal, T> onRefusal) {
        try {
            return CompletableFuture.supplyAsync(
                    () -> this.logged(action, work, onRefusal), this.database.getExecutor());
        } catch (RejectedExecutionException ex) {
            return CompletableFuture.failedFuture(new DatabaseUnavailableException("Database is closed.", ex));
        }
    }

    private <T> T logged(String action, Function<Session, T> work, Function<Refusal, T> onRefusal) {
        try {
            return this.repeated(work);
        } catch (Refusal refusal) {
            return onRefusal.apply(refusal);
        } catch (CancellationException ex) {
            // The caller gave up, nothing was booked
            throw ex;
        } catch (DatabaseUnavailableException ex) {
            this.connection.getLogger().warning("Could not " + action + ": " + ex.getMessage());
            throw ex;
        } catch (RuntimeException ex) {
            this.connection.getLogger().log(Level.SEVERE, "Could not " + action, ex);
            throw ex;
        }
    }

    private <T> T repeated(Function<Session, T> work) {
        boolean connectionLost = false;
        for (int attempt = 1; ; attempt++) {
            try {
                return this.connection.fromTransaction(work);
            } catch (DatabaseUnavailableException ex) {
                if (connectionLost || !this.isConnected()) throw ex;
                connectionLost = true;
            } catch (RuntimeException ex) {
                if (attempt >= MAX_ATTEMPTS || !isTryAgain(ex)) throw ex;
                pause();
            }
        }
    }

    static boolean isTryAgain(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && TRY_AGAIN.contains(sql.getErrorCode())) return true;
        }
        return false;
    }

    private static void pause() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(1, MAX_PAUSE_MILLIS));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new DatabaseUnavailableException("Database is closed.", ex);
        }
    }
}
