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

import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import de.datenente.cyberente.utils.hibernate.HibernateDatabase;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The one place where the choices of players are saved, for all plugins and all servers. The truth is in the shared
 * database; the player carries a copy, so everything works while the database is away. What he chooses then is saved as
 * soon as it is back. If two servers know something different, the newest choice counts.
 */
public final class SettingStore implements Listener {

    /** How soon players are compared again after the database was away. */
    private static final Duration RETRY = Duration.ofSeconds(10);

    private record Known(Setting<?> setting, Consumer<Player> onChange) {}

    private final Logger logger;
    private final TaskScheduler scheduler;
    private final SettingDatabase database;
    private final Map<String, Known> settings = new ConcurrentHashMap<>();

    /** Players whose copy and the database may differ. */
    private final Map<UUID, Player> waiting = new ConcurrentHashMap<>();

    /** Said once, not every few seconds. */
    private volatile boolean failing;

    public SettingStore(Logger logger, TaskScheduler scheduler, SettingTable database) {
        this(logger, scheduler, (SettingDatabase) database);
    }

    SettingStore(Logger logger, TaskScheduler scheduler, SettingDatabase database) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.database = database;
    }

    // region Lifecycle
    public void start() {
        this.scheduler.runAsyncTimer(task -> retry(), RETRY, RETRY);
    }

    void retry() {
        if (!this.database.isConnected()) return;
        for (Player player : List.copyOf(this.waiting.values())) {
            if (this.waiting.remove(player.getUniqueId()) != null) compare(player);
        }
    }

    public void stop() {
        this.database.close();
    }
    // endregion

    // region For plugins
    /** Only settings that are added are the same on all servers. While the plugin is being enabled. */
    public <T> Setting<T> add(Setting<T> setting) {
        return add(setting, player -> {});
    }

    /**
     * @param onChange runs on the player's thread after each change, also when a choice of another server arrives shortly
     *     after the join
     */
    public <T> Setting<T> add(Setting<T> setting, Consumer<Player> onChange) {
        if (this.settings.putIfAbsent(setting.id(), new Known(setting, onChange)) != null) {
            throw new IllegalArgumentException("There already is a setting " + setting.id());
        }
        return setting;
    }

    /** On the player's thread. */
    public <T> void choose(Player player, Setting<T> setting, T value) {
        save(player, setting, setting.text(value));
    }

    /** Back to "not set". On the player's thread. */
    public void reset(Player player, Setting<?> setting) {
        save(player, setting, null);
    }

    private void save(Player player, Setting<?> setting, @Nullable String value) {
        Known known = this.settings.get(setting.id());
        if (known == null) throw new IllegalArgumentException("The setting " + setting.id() + " was not added");
        SavedChoice choice = SavedChoice.now(value, setting.here(player));
        setting.put(player, choice);
        known.onChange().accept(player);
        upload(player, Map.of(setting.id(), choice));
    }
    // endregion

    // region Database
    /** The player waits if the database is away. */
    private void upload(Player player, Map<String, SavedChoice> choices) {
        if (!this.database.isConnected()) {
            this.waiting.put(player.getUniqueId(), player);
            return;
        }
        this.database.save(player.getUniqueId(), choices).whenComplete((done, error) -> {
            if (error != null) failed(player, "save", error);
            else this.failing = false;
        });
    }

    private void compare(Player player) {
        if (!this.database.isConnected()) {
            this.waiting.put(player.getUniqueId(), player);
            return;
        }
        this.database.load(player.getUniqueId()).whenComplete((saved, error) -> {
            if (error != null) failed(player, "load", error);
            else this.scheduler.runOn(player, () -> merge(player, saved), null);
        });
    }

    private void failed(Player player, String action, Throwable error) {
        if (player.isConnected()) this.waiting.put(player.getUniqueId(), player);
        Throwable cause = HibernateDatabase.unwrap(error);
        // The connection says itself that it is gone
        if (cause instanceof DatabaseUnavailableException || this.failing) return;
        this.failing = true;
        this.logger.log(Level.WARNING, "Could not " + action + " the settings of a player, trying again", cause);
    }

    /** On the player's thread. */
    void merge(Player player, Map<String, SavedChoice> saved) {
        Map<String, SavedChoice> newer = new HashMap<>();
        for (Known known : this.settings.values()) {
            Setting<?> setting = known.setting();
            SavedChoice here = setting.here(player);
            SavedChoice there = saved.get(setting.id());
            if (there == null || here != null && here.isNewerThan(there)) {
                if (here == null) continue;
                // Also marks an old value as taken over
                setting.put(player, here);
                newer.put(setting.id(), here);
            } else if (!there.equals(here)) {
                setting.put(player, there);
                known.onChange().accept(player);
            }
        }
        if (!newer.isEmpty()) upload(player, newer);
    }
    // endregion

    // region Players
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        compare(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.waiting.remove(event.getPlayer().getUniqueId());
    }
    // endregion
}
