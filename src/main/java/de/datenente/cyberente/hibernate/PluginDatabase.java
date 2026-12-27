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

import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import de.datenente.cyberente.utils.hibernate.HibernateDatabase;
import java.util.concurrent.ExecutorService;
import lombok.Getter;

/**
 * The database for a plugin that builds on this one, see {@link Databases#openFor}: the same server and settings, but
 * its own connection and threads, so slow or broken work there does not hold up inventories and homes. Use
 * {@link #supplyAsync} directly or hand both getters to repositories.
 */
@Getter
public final class PluginDatabase implements HibernateDatabase, AutoCloseable {

    private final HibernateConnection hibernateConnection;
    private final ExecutorService executor;

    PluginDatabase(HibernateConnection hibernateConnection, ExecutorService executor) {
        this.hibernateConnection = hibernateConnection;
        this.executor = executor;
    }

    /** Lets queued work finish and closes the connection for good. Call it in {@code onDisable} of the plugin. */
    @Override
    public void close() {
        Databases.close(this.executor, this.hibernateConnection);
    }
}
