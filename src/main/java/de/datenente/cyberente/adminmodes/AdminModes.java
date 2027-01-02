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
package de.datenente.cyberente.adminmodes;

import de.datenente.cyberente.menu.ModWindows;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * Shows a player which special modes he is in: one bar at the top with all of them, and a frame around the screen with our
 * Java mod. Nobody else sees it.
 *
 * <pre>{@code
 * ModeSign sign = core.getAdminModes().add(this, new AdminMode(messages.text(NAME), ModeColor.ADMIN));
 * sign.show(player, true);
 * }</pre>
 *
 * <p>The sign only shows: the plugin keeps who is in its mode, and says it again when he joins. It goes by itself when he
 * leaves or the plugin stops.
 */
public final class AdminModes implements Listener {

    private record Entry(Plugin plugin, AdminMode mode) {}

    /** @param entries never empty, the one for the colour first */
    private record Shown(List<Entry> entries, BossBar bar) {}

    private final TaskScheduler scheduler;
    private final Messages messages;
    private final ModFrame frame;

    /** Changed on the thread of the player. */
    private final Map<UUID, Shown> shown = new ConcurrentHashMap<>();

    public AdminModes(Plugin core, TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.frame = new ModFrame(core);
    }

    /** Once for each mode, in {@code onEnable}. */
    public ModeSign add(Plugin plugin, AdminMode mode) {
        Entry entry = new Entry(plugin, mode);
        return (player, isOn) -> this.scheduler.runOn(
                player,
                () -> change(player, entries -> {
                    entries.remove(entry);
                    if (isOn && plugin.isEnabled()) entries.add(entry);
                }),
                null);
    }

    /** The core stops: there are no tasks any more. */
    public void stop() {
        for (Player player : Bukkit.getOnlinePlayers()) change(player, List::clear);
    }

    private void change(Player player, Consumer<List<Entry>> change) {
        Shown before = this.shown.get(player.getUniqueId());
        List<Entry> entries = before == null ? new ArrayList<>() : new ArrayList<>(before.entries());
        change.accept(entries);
        entries.sort(Comparator.comparing(entry -> entry.mode().color()));
        if (entries.equals(before == null ? List.of() : before.entries())) return;
        if (entries.isEmpty()) {
            this.shown.remove(player.getUniqueId());
            player.hideBossBar(before.bar());
        } else {
            BossBar bar = before == null ? null : before.bar();
            this.shown.put(player.getUniqueId(), new Shown(entries, show(player, bar, entries)));
        }
        sendFrame(player);
    }

    private BossBar show(Player player, @Nullable BossBar bar, List<Entry> entries) {
        BossBar.Color color = entries.getFirst().mode().color().bar();
        if (bar != null) return bar.name(names(entries)).color(color);
        BossBar added = BossBar.bossBar(names(entries), BossBar.MAX_PROGRESS, color, BossBar.Overlay.PROGRESS);
        player.showBossBar(added);
        return added;
    }

    private Component names(List<Entry> entries) {
        List<Component> names = entries.stream()
                .map(Entry::mode)
                .map(mode -> mode.name().colorIfAbsent(mode.color().color()))
                .toList();
        return Component.join(JoinConfiguration.separator(this.messages.text("admin-mode.separator")), names);
    }

    private void sendFrame(Player player) {
        Shown now = this.shown.get(player.getUniqueId());
        this.frame.send(
                player,
                now == null ? null : now.entries().getFirst().mode().color().color());
    }

    // region Events
    /** The mod says shortly after the join that it listens. */
    @EventHandler
    public void onChannel(PlayerRegisterChannelEvent event) {
        if (!event.getChannel().equals(ModWindows.CHANNEL)) return;
        Player player = event.getPlayer();
        this.scheduler.runOn(
                player,
                () -> {
                    if (this.shown.containsKey(player.getUniqueId())) sendFrame(player);
                },
                null);
    }

    /** After the plugins, which end their modes here. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Shown before = this.shown.remove(event.getPlayer().getUniqueId());
        if (before != null) event.getPlayer().hideBossBar(before.bar());
    }

    @EventHandler
    public void onPluginStop(PluginDisableEvent event) {
        for (UUID id : this.shown.keySet()) {
            Player player = Bukkit.getPlayer(id);
            if (player == null) continue;
            this.scheduler.runOn(
                    player,
                    () -> change(
                            player,
                            entries -> entries.removeIf(entry -> entry.plugin().equals(event.getPlugin()))),
                    null);
        }
    }
    // endregion
}
