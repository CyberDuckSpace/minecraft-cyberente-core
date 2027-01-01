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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.serverdata.DataScopes;
import jakarta.persistence.Table;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * Copies rows when this server saves a kind of data under another key than last time, because {@code sync} changed
 * (ADR-074): from the old key to the new one, only what the new key is missing, so a group keeps what its other servers
 * use. The old rows stay as a backup. The last key of each table is in a file of Core.
 */
public final class ScopeMoves {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final DataScopes scopes;
    private final Logger logger;

    /** Table to the key it was written with last. */
    private final Map<String, String> last;

    public ScopeMoves(Path file, DataScopes scopes, Logger logger) {
        this.file = file;
        this.scopes = scopes;
        this.logger = logger;
        this.last = read(file, logger);
    }

    /** After the tables are made. Never throws: what fails is logged and tried again on the next start. */
    public void run(DataSource dataSource, Collection<Class<?>> entities) {
        try (Connection connection = dataSource.getConnection()) {
            this.run(connection, entities);
        } catch (SQLException ex) {
            this.logger.log(Level.WARNING, "Could not check the keys of the data: " + ex.getMessage(), ex);
        }
    }

    /** Like {@link #run(DataSource, Collection)} on a connection that stays open. */
    public synchronized void run(Connection connection, Collection<Class<?>> entities) {
        boolean changed = false;
        try {
            for (Class<?> entity : entities) {
                DataOf kind = entity.getAnnotation(DataOf.class);
                Table table = entity.getAnnotation(Table.class);
                if (kind == null || table == null || !Scoped.class.isAssignableFrom(entity)) continue;
                changed |= this.move(connection, table.name(), kind);
            }
        } catch (SQLException ex) {
            this.logger.log(Level.WARNING, "Could not check the keys of the data: " + ex.getMessage(), ex);
        }
        if (changed) this.save();
    }

    /** @return whether the remembered key changed */
    private boolean move(Connection connection, String table, DataOf kind) throws SQLException {
        String now = this.scopes.key(kind.value());
        String before = this.last.get(table);
        if (now.equals(before)) return false;
        if (before != null && kind.copy()) {
            int rows = copy(connection, table, before, now);
            this.logger.info("Copied " + rows + " rows of " + table + " that " + now + " did not have yet from "
                    + before + " (sync changed, ADR-074). The old rows stay.");
        }
        this.last.put(table, now);
        return true;
    }

    /** Every column but the key and those the database counts itself. The modes of a key go with it. */
    static int copy(Connection connection, String table, String from, String to) throws SQLException {
        List<String> columns = columns(connection, table);
        String list = String.join(
                ", ", columns.stream().map(column -> "`" + column + "`").toList());
        String sql = "INSERT IGNORE INTO `" + table + "` (`" + Scoped.COLUMN + "`, " + list
                + ") SELECT CONCAT(?, SUBSTRING(`" + Scoped.COLUMN + "`, CHAR_LENGTH(?) + 1)), " + list + " FROM `"
                + table
                + "` WHERE `" + Scoped.COLUMN + "` = ? OR LEFT(`" + Scoped.COLUMN + "`, CHAR_LENGTH(?)) = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, to);
            statement.setString(2, from);
            statement.setString(3, from);
            statement.setString(4, from + PlayMode.SEPARATOR);
            statement.setString(5, from + PlayMode.SEPARATOR);
            return statement.executeUpdate();
        }
    }

    private static List<String> columns(Connection connection, String table) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();
        List<String> columns = new ArrayList<>();
        try (ResultSet rows = meta.getColumns(connection.getCatalog(), null, table, null)) {
            while (rows.next()) {
                String name = rows.getString("COLUMN_NAME");
                boolean counted = "YES".equals(rows.getString("IS_AUTOINCREMENT"));
                if (!counted && !Scoped.COLUMN.equalsIgnoreCase(name)) columns.add(name);
            }
        }
        return columns;
    }

    private void save() {
        try {
            Path temporary = this.file.resolveSibling(this.file.getFileName() + ".tmp");
            Files.writeString(temporary, GSON.toJson(this.last), StandardCharsets.UTF_8);
            Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not save " + this.file + ", copying again on the next start", ex);
        }
    }

    private static Map<String, String> read(Path file, Logger logger) {
        Map<String, String> keys = new TreeMap<>();
        if (!Files.exists(file)) return keys;
        try {
            Map<String, String> saved = GSON.fromJson(
                    Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Map<String, String>>() {}.getType());
            if (saved != null) keys.putAll(saved);
        } catch (IOException | RuntimeException ex) {
            logger.log(Level.WARNING, "Could not read " + file + ", nothing is copied this time", ex);
        }
        return keys;
    }
}
