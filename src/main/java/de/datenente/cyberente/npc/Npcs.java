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
package de.datenente.cyberente.npc;

import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.logging.Logger;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * The NPCs admins place with {@code /npc}. Other plugins add what an NPC can do:
 *
 * <pre>{@code
 * core.getNpcs().register(new ShopNpc(shop, messages)); // implements NpcKind
 * }</pre>
 *
 * NPCs live and answer even while {@code /npc} is switched off; one whose kind nobody has registered says so.
 */
public final class Npcs {

    /** For {@code /npc}. Clicking is for everybody. */
    public static final String PERMISSION = "cyberente.npc";

    /** To choose a command that runs with the rights of the console. */
    static final String ADMIN_PERMISSION = "cyberente.npc.admin";

    /** Leads to another server; the target is its name. */
    public static final String SERVER_KIND = "server";

    public static final String BANK_KIND = "bank";

    private static final String COMMAND_KIND = "command";
    private static final String ADMIN_COMMAND_KIND = "command admin";

    private final Plugin plugin;
    private final Logger logger;
    private final TaskScheduler scheduler;
    private final Messages messages;
    private final NpcsFile file;
    private final NpcKinds kinds = new NpcKinds();
    private final PlacedRole role;
    private final PlacedNpcs placed;
    private final NpcClicks clicks;

    /** Empty while {@code /npc} is switched off. */
    @Getter
    private List<Command> commands = List.of();

    /**
     * @param folder of {@code npcs.json}
     * @param hidden players the NPCs must not give away
     */
    public Npcs(Plugin plugin, Path folder, TaskScheduler scheduler, Messages messages, Predicate<Player> hidden) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.scheduler = scheduler;
        this.messages = messages;
        this.file = new NpcsFile(this.logger, folder, scheduler::runAsync);
        this.role = new PlacedRole(this.file, this.kinds, hidden, messages);
        this.placed = new PlacedNpcs(this.logger, scheduler, this.file, this.role);
        this.clicks = new NpcClicks(this.file, this.kinds, this.placed, messages, System::nanoTime);
    }

    /**
     * Adds something NPCs can do. Any time, but best while the plugin is being enabled.
     *
     * @throws IllegalArgumentException if the id is no word or taken
     */
    public void register(NpcKind kind) {
        this.kinds.add(kind);
    }

    // region NPCs a plugin has placed itself
    /**
     * Hands one over that is from before there was {@code /npc}: it stays where it is and comes into the list. Take the own
     * mark off first. On its thread, also while it is being added to the world.
     *
     * @param kind one without a target
     */
    public void adopt(Mannequin npc, NpcKind kind) {
        this.placed.adopt(npc, kind);
    }

    /** Whether an entity is one of these NPCs, whatever it does. */
    public boolean isNpc(Entity entity) {
        return this.placed.isNpc(entity);
    }

    /**
     * What an NPC does right now: the {@link NpcKind#id} of its kind, also of kinds of Core and of other plugins. Empty for all
     * other entities and while nobody has registered the kind. An admin can change it at any time, so ask again and again.
     */
    public Optional<String> kindOf(Entity npc) {
        return this.file
                .find(npc.getUniqueId().toString())
                .map(SavedNpc::kind)
                .filter(kind -> this.kinds.find(kind).isPresent());
    }

    /** How an NPC of this kind looks right now; empty for all other entities, also once it does something else. */
    public Optional<NpcLook> lookOf(Entity npc, NpcKind kind) {
        return this.file
                .find(npc.getUniqueId().toString())
                .filter(saved -> saved.kind().equals(kind.id()))
                .map(this.role::look);
    }

    /**
     * For another figure in the place of an NPC, for example with a skin only some players have: clicks and {@code /npc} mean
     * the NPC. The plugin has to remove it itself. Before the figure is in the world.
     */
    public void standIn(Entity figure, Mannequin npc) {
        PlacedNpcs.standIn(figure, npc);
    }
    // endregion

    /** In {@code onEnable}, before the first world is loaded. */
    public void start() {
        Bukkit.getPluginManager().registerEvents(this.placed, this.plugin);
        Bukkit.getPluginManager().registerEvents(new ClickNpcListener(this.placed, this.clicks::click), this.plugin);
    }

    /** {@code /npc} and the NPCs that run commands. */
    public void startCommands(Menus menus) {
        register(new CommandKind(COMMAND_KIND, null, this.messages, Player::performCommand));
        register(new CommandKind(ADMIN_COMMAND_KIND, ADMIN_PERMISSION, this.messages, this::runAsConsole));
        NpcList list = new NpcList(this.file, this.placed, this.role, menus, this.messages);
        this.commands = List.of(
                new NpcCommand(this.file, this.kinds, this.placed, this.clicks, list, this.scheduler, this.messages));
    }

    private void runAsConsole(Player player, String command) {
        this.logger.info(player.getName() + " clicked an NPC, the console runs: /" + command);
        this.scheduler.runGlobal(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
    }

    /** Writes what is not saved yet. */
    public void stop() {
        this.file.write();
    }
}
