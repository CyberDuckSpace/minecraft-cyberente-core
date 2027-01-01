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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HibernateDatabaseTest {

    private static final RuntimeException DEADLOCK = new RuntimeException(new SQLException("test", "40001", 1213));
    private static final Function<Session, String> WORK = session -> "done";

    private final Logger logger = mock();
    private final HibernateConnection connection = mock();

    @BeforeEach
    void prepare() {
        when(this.connection.getLogger()).thenReturn(this.logger);
    }

    private HibernateDatabase database(Executor executor) {
        return new HibernateDatabase() {
            @Override
            public HibernateConnection getHibernateConnection() {
                return HibernateDatabaseTest.this.connection;
            }

            @Override
            public Executor getExecutor() {
                return executor;
            }
        };
    }

    @Test
    void aConflictIsTriedAgainOnlyWhereItIsWanted() {
        when(this.connection.fromTransaction(WORK)).thenThrow(DEADLOCK).thenReturn("done");
        assertEquals(
                "done", database(Runnable::run).supplyRepeatedly("test", WORK).join());
        verify(this.connection, times(2)).fromTransaction(WORK);
        verify(this.logger, never()).log(any(), anyString(), any(Throwable.class));

        when(this.connection.fromTransaction(WORK)).thenThrow(DEADLOCK).thenReturn("done");
        Throwable failure = assertThrows(
                CompletionException.class,
                () -> database(Runnable::run).supplyAsync("test", WORK).join());
        assertSame(DEADLOCK, failure.getCause());
        verify(this.logger).log(eq(Level.SEVERE), anyString(), eq(DEADLOCK));
    }

    @Test
    void withoutADatabaseItIsOneLineInTheLog() {
        when(this.connection.fromTransaction(WORK)).thenThrow(new DatabaseUnavailableException("No connection."));
        assertThrows(
                CompletionException.class,
                () -> database(Runnable::run).supplyRepeatedly("test", WORK).join());
        verify(this.connection).fromTransaction(WORK);
        verify(this.logger).warning("Could not test: No connection.");
        verify(this.logger, never()).log(any(), anyString(), any(Throwable.class));
    }

    @Test
    void afterTheEndNothingIsStarted() {
        HibernateDatabase closed = database(task -> {
            throw new RejectedExecutionException();
        });
        assertThrows(
                CompletionException.class,
                () -> closed.supplyRepeatedly("test", WORK).join());
        verify(this.connection, never()).fromTransaction(WORK);
    }
}
