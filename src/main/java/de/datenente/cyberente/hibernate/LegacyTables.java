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

import jakarta.persistence.Table;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * Renames tables from before ADR-074 to {@code old_<name>}, before Hibernate makes the new ones. They stay as they are,
 * as a backup. Two servers may start at once: the second finds the table renamed already.
 */
public final class LegacyTables {

    private LegacyTables() {}

    /** The name a table from before has after {@link #renameOld}. */
    public static String old(String table) {
        return Scoped.OLD_PREFIX + table;
    }

    /**
     * @param entities all of a connection; only {@link Scoped} ones are looked at
     * @return the tables this call renamed
     */
    public static Set<String> renameOld(DataSource dataSource, Collection<Class<?>> entities, Logger logger) {
        Set<String> renamed = new HashSet<>();
        try (Connection connection = dataSource.getConnection()) {
            for (Class<?> entity : entities) {
                if (!Scoped.class.isAssignableFrom(entity)) continue;
                Table table = entity.getAnnotation(Table.class);
                if (table == null || table.name().isEmpty()) continue;
                if (renameIfOld(connection, table.name(), logger)) renamed.add(table.name());
            }
        } catch (SQLException ex) {
            logger.log(Level.WARNING, "Could not look for tables from before: " + ex.getMessage(), ex);
        }
        return renamed;
    }

    /** @return whether this call renamed it */
    private static boolean renameIfOld(Connection connection, String name, Logger logger) throws SQLException {
        if (!exists(connection, name) || hasScope(connection, name)) return false;
        String old = old(name);
        if (exists(connection, old)) {
            logger.severe("Table " + name + " has no column " + Scoped.COLUMN + ", but " + old
                    + " exists already. Nothing renamed; move one of them by hand.");
            return false;
        }
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("RENAME TABLE `" + name + "` TO `" + old + "`");
            logger.info("Kept table " + name + " from before as " + old + " (ADR-074), a new one is made.");
            return true;
        } catch (SQLException ex) {
            // Another server was faster
            if (exists(connection, name) && !hasScope(connection, name)) throw ex;
            return false;
        }
    }

    static boolean exists(Connection connection, String table) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();
        try (ResultSet tables = meta.getTables(connection.getCatalog(), null, table, new String[] {"TABLE"})) {
            while (tables.next()) {
                if (table.equalsIgnoreCase(tables.getString("TABLE_NAME"))) return true;
            }
            return false;
        }
    }

    private static boolean hasScope(Connection connection, String table) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();
        try (ResultSet columns = meta.getColumns(connection.getCatalog(), null, table, Scoped.COLUMN)) {
            return columns.next();
        }
    }
}
