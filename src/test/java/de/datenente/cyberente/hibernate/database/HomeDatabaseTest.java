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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class HomeDatabaseTest {

    private final HibernateConnection connection = mock(HibernateConnection.class);
    private final HomeDatabase homes = new HomeDatabase(this.connection, Runnable::run, "test");
    private final UUID player = UUID.randomUUID();

    HomeDatabaseTest() {
        when(this.connection.getLogger()).thenReturn(mock(Logger.class));
    }

    @Test
    void homeNamesAreLoadedAgainAfterTheDatabaseWasDownAtJoin() {
        when(this.connection.fromTransaction(any()))
                .thenThrow(new DatabaseUnavailableException("down"))
                .thenReturn(List.of("haus"));

        assertTrue(this.homes.refreshHomeNames(this.player).isCompletedExceptionally());
        assertEquals(List.of(), this.homes.getCachedHomeNames(this.player));
        assertEquals(List.of("haus"), this.homes.getCachedHomeNames(this.player));
    }

    @Test
    void knownHomeNamesStayWhenAReloadFails() {
        when(this.connection.fromTransaction(any()))
                .thenReturn(List.of("haus"))
                .thenThrow(new DatabaseUnavailableException("down"));

        this.homes.refreshHomeNames(this.player);
        this.homes.reloadCachedHomeNames(this.player);

        assertEquals(List.of("haus"), this.homes.getCachedHomeNames(this.player));
    }
}
