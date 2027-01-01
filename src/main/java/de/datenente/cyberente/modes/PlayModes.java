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
package de.datenente.cyberente.modes;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.messages.Messages;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * The modes of this server: which worlds belong to which, and in which each player is. A mode is a set of world groups in
 * {@code worlds.json}; a plugin adds its own with {@link #register}. Without any, everything is {@link PlayMode#MAIN}.
 *
 * <p>The mode of a player is that of the items he carries. So items, ender chest and purse always change together, also while his items
 * wait for the database and on Folia, where a change of the world is noticed up to a second later.
 */
public final class PlayModes {

    private final Logger logger;
    private final Messages messages;
    private final Map<UUID, PlayMode> players = new ConcurrentHashMap<>();
    private final Map<PlayMode, String> names = new ConcurrentHashMap<>();

    private volatile @Nullable WorldsConfig worlds;
    private volatile ModeGroups groups = ModeGroups.NONE;

    public PlayModes(Logger logger, Messages messages) {
        this.logger = logger;
        this.messages = messages;
    }

    /** Only the core calls it, as soon as {@code worlds.json} is read. */
    public void start(WorldsConfig config) {
        this.worlds = config;
        read(config);
        for (String problem : this.groups.problems()) {
            this.logger.warning(WorldsConfig.FILE_NAME + ": modes: " + problem);
        }
    }

    private void read(WorldsConfig config) {
        this.groups = ModeGroups.read(config.getModes());
    }

    /**
     * Makes sure that these worlds are a mode of their own and stay one: written to {@code worlds.json}, where they get a
     * world group of the mode. A world in a group of another mode is taken out of it. Call it in {@code onEnable}, each time.
     *
     * @param id see {@link PlayMode#id}, never change it
     * @param name for players
     * @param worlds names of the worlds, they need not exist yet
     * @throws IllegalStateException if the inventories are not started, or an admin gave the group {@code id} to another mode
     */
    public synchronized PlayMode register(String id, String name, Collection<String> worlds) {
        WorldsConfig config = this.worlds;
        if (config == null) throw new IllegalStateException("The inventories are not started yet");
        PlayMode mode = new PlayMode(id);
        if (mode.isMain()) throw new IllegalArgumentException("The main mode is always there");
        String group = this.groups.modes().entrySet().stream()
                .filter(entry -> entry.getValue().equals(mode))
                .map(Map.Entry::getKey)
                .sorted()
                .findFirst()
                .orElse(id);
        PlayMode other = this.groups.of(group);
        if (!other.isMain() && !other.equals(mode)) {
            throw new IllegalStateException("World group " + group + " belongs to the mode " + other.id());
        }
        config.addMode(id, group);
        read(config);
        for (String world : worlds) move(config, world, group, mode);
        this.names.put(mode, name);
        return mode;
    }

    private void move(WorldsConfig config, String world, String group, PlayMode mode) {
        String present = config.getWorldGroupKey(world);
        if (present != null) {
            if (this.groups.of(present).equals(mode)) return;
            this.logger.warning("World " + world + " is in the mode " + mode.id()
                    + " now: taken out of the world group " + present);
            config.removeWorldGroup(present, world);
        }
        config.addWorldGroup(group, world);
    }

    /**
     * Names the main mode for players, for the plugin that fills it. Only the name: id and data stay. Call it in
     * {@code onEnable}, each time; without it there is a general one.
     */
    public void nameMain(String name) {
        this.names.put(PlayMode.MAIN, name);
    }

    // region Ask
    /** The main mode and all others, from any thread. */
    public List<PlayMode> all() {
        List<PlayMode> others = this.groups.modes().values().stream()
                .distinct()
                .filter(mode -> !mode.isMain())
                .toList();
        return Stream.concat(Stream.of(PlayMode.MAIN), others.stream()).toList();
    }

    /** Whether there is a mode besides the main one, so that texts have to name it. */
    public boolean isSplit() {
        return all().size() > 1;
    }

    /** For what somebody does here: the mode of a player; the main one for the console. From any thread. */
    public PlayMode of(CommandSender sender) {
        return sender instanceof Player player ? of(player.getUniqueId()) : PlayMode.MAIN;
    }

    /** The mode a player is in, the main one if he is not on this server. From any thread. */
    public PlayMode of(UUID player) {
        return this.players.getOrDefault(player, PlayMode.MAIN);
    }

    public PlayMode of(World world) {
        return ofWorld(world.getName());
    }

    /** The main mode for a world that does not exist. */
    public PlayMode ofWorld(String world) {
        WorldsConfig config = this.worlds;
        return config == null ? PlayMode.MAIN : this.groups.of(config.getWorldGroupKey(world));
    }

    /** The main mode for a world group that is in no other. */
    public PlayMode ofGroup(String worldGroup) {
        return this.groups.of(worldGroup);
    }

    /** What players read; the id if no plugin gave it a name. */
    public String name(PlayMode mode) {
        String name = this.names.get(mode);
        if (name != null) return name;
        return mode.isMain() ? this.messages.raw("modes.main") : mode.id();
    }
    // endregion

    // region For the inventories
    /** The player carries the items of this world group now. On his thread. */
    public void carries(Player player, String group) {
        PlayMode now = this.groups.of(group);
        PlayMode before = this.players.put(player.getUniqueId(), now);
        if (before != null && !before.equals(now)) new PlayModeChangeEvent(player, before, now).callEvent();
    }

    public void forget(UUID player) {
        this.players.remove(player);
    }
    // endregion
}
