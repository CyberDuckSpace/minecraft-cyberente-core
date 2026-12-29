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
package de.datenente.cyberente.names;

import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.preferences.SettingStore;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.settings.PlayerSettings;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Names in the style of their players, see {@link PlayerNames}. Without it all names are plain. */
public final class NameModule {

    /** How fast a new party or the end of AFK shows up. */
    private static final long UPDATE_TICKS = 20L;

    private final TaskScheduler scheduler;
    private final SettingStore store;
    private final NameDisplay display;
    private final NameListener listener;
    private final NameSettings settings;

    /** Without them the name above the head has no color. */
    private final boolean hasTeams;

    public NameModule(
            PlayerNames names,
            ServerPlatform platform,
            TaskScheduler scheduler,
            SettingStore store,
            Menus menus,
            Messages messages) {
        this.store = store;
        this.scheduler = scheduler;
        this.hasTeams = platform.supportsScoreboards();
        this.display = new NameDisplay(names, this.hasTeams ? new NameTeams() : null);
        this.listener = new NameListener(names, this.display);
        this.settings = new NameSettings(store, names, this.display, menus, messages);
    }

    /** @param parties whether there are parties a player can hide */
    public void start(Plugin plugin, PlayerSettings playerSettings, boolean parties) {
        // The core starts before the worlds, scoreboards are there with the first tick
        this.scheduler.runGlobal(this.display::clearTeams);
        this.store.add(NameChoice.STYLE, this.settings::update);
        this.store.add(NameChoice.HEAD_COLOR, this.settings::update);
        this.store.add(NameChoice.PARTY, this.settings::update);
        playerSettings.add(this.settings.style());
        if (this.hasTeams) playerSettings.add(this.settings.headColor());
        if (parties) playerSettings.add(this.settings.party());
        Bukkit.getPluginManager().registerEvents(this.listener, plugin);
        this.scheduler.runGlobalTimer(handle -> updateAll(), UPDATE_TICKS, UPDATE_TICKS);
    }

    private void updateAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.scheduler.runOn(player, () -> this.display.update(player), null);
        }
    }

    public void stop() {
        this.display.clearTeams();
    }
}
