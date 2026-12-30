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
package de.datenente.cyberente.preferences;

import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.hibernate.Transactions;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Function;
import org.hibernate.Session;

/** The table {@code player_settings} in the database all servers share. */
public final class SettingTable implements SettingDatabase {

    /** For {@code Databases#openShared}. */
    public static final Class<?>[] ENTITIES = {SQLPlayerSetting.class};

    /** The choice first: it compares with the time that is still the old one. */
    private static final String SAVE =
            "INSERT INTO player_settings (scope, playerUuid, setting, choice, changedAt)"
                    + " VALUES (:scope, :player, :setting, :choice, :changedAt)"
                    + " ON DUPLICATE KEY UPDATE choice = IF(VALUES(changedAt) > changedAt, VALUES(choice), choice),"
                    + " changedAt = GREATEST(changedAt, VALUES(changedAt))";

    private final PluginDatabase database;
    private final Transactions transactions;
    /** Key of the settings of this server (ADR-074). */
    private final String scope;

    public SettingTable(PluginDatabase database, String scope) {
        this.database = database;
        this.scope = scope;
        this.transactions = new Transactions(database.getHibernateConnection());
    }

    @Override
    public boolean isConnected() {
        return this.database.getHibernateConnection().isConnected();
    }

    @Override
    public CompletableFuture<Map<String, SavedChoice>> load(UUID player) {
        return run(session -> {
            Map<String, SavedChoice> choices = new HashMap<>();
            for (Object[] row : session.createNativeQuery(
                            "SELECT setting, choice, changedAt FROM player_settings"
                                    + " WHERE scope = :scope AND playerUuid = :player",
                            Object[].class)
                    .setParameter("scope", this.scope)
                    .setParameter("player", player.toString())
                    .getResultList()) {
                choices.put((String) row[0], new SavedChoice(((Number) row[2]).longValue(), (String) row[1]));
            }
            return choices;
        });
    }

    @Override
    public CompletableFuture<Void> save(UUID player, Map<String, SavedChoice> choices) {
        return run(session -> {
            choices.forEach((setting, choice) -> session.createNativeMutationQuery(SAVE)
                    .setParameter("scope", this.scope)
                    .setParameter("player", player.toString())
                    .setParameter("setting", setting)
                    .setParameter("choice", choice.value(), String.class)
                    .setParameter("changedAt", choice.changedAt())
                    .executeUpdate());
            return null;
        });
    }

    private <T> CompletableFuture<T> run(Function<Session, T> work) {
        try {
            return CompletableFuture.supplyAsync(() -> this.transactions.run(work), this.database.getExecutor());
        } catch (RejectedExecutionException ex) {
            return CompletableFuture.failedFuture(new DatabaseUnavailableException("Database is closed.", ex));
        }
    }

    @Override
    public void close() {
        this.database.close();
    }
}
