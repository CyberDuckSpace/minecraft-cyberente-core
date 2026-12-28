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
package de.datenente.cyberente.invsee;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.inventories.InventoryAccess;
import de.datenente.cyberente.inventories.ItemContainer;
import de.datenente.cyberente.inventories.LogEntry;
import de.datenente.cyberente.invsee.InvseeWindow.Target;
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.PlayerLookup;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * {@code /invsee <spieler> [ender|log]}: shows and changes the items of a player, online or offline, and lists who
 * changed what.
 */
public final class InvseeCommand extends Command implements TreeCommand {

    static final String MODIFY_PERMISSION = "cyberente.invsee.modify";
    static final String ENDER = "ender";
    static final String LOG = "log";
    private static final int LOG_PAGE_SIZE = 8;
    private static final int MAX_LOG_PAGE = 1000;
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("dd.MM.yy HH:mm");

    private final PlayerDatabase players;
    private final InventoryAccess access;
    private final TaskScheduler scheduler;
    private final Messages messages;

    public InvseeCommand(PlayerDatabase players, InventoryAccess access, TaskScheduler scheduler, Messages messages) {
        super(
                "invsee",
                messages.raw("command.invsee.description-offline"),
                messages.raw("command.invsee.usage-log"),
                List.of());
        this.setPermission("cyberente.invsee");
        this.players = players;
        this.access = access;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player viewer)) {
            this.messages.send(sender, "common.player-only");
            return true;
        }
        String name = args.length >= 1 ? args[0] : null;
        String part = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        OptionalInt page = args.length >= 3 ? page(args[2]) : OptionalInt.of(1);
        boolean isLog = part.equals(LOG);
        boolean known = isLog || part.isEmpty() || part.equals(ENDER);
        if (name == null || !known || page.isEmpty() || args.length > (isLog ? 3 : 2)) {
            this.messages.send(viewer, "common.usage", this.getUsage());
            return true;
        }
        this.find(viewer, name, target -> {
            if (isLog) {
                this.showLog(viewer, target, page.getAsInt());
            } else {
                this.openWindow(viewer, target, part.isEmpty() ? ItemContainer.INVENTORY : ItemContainer.ENDER_CHEST);
            }
        });
        return true;
    }

    private static OptionalInt page(String text) {
        try {
            int page = Integer.parseInt(text);
            return page >= 1 && page <= MAX_LOG_PAGE ? OptionalInt.of(page) : OptionalInt.empty();
        } catch (NumberFormatException ex) {
            return OptionalInt.empty();
        }
    }

    /** Online players are found without the database. */
    private void find(Player viewer, String name, Consumer<Target> then) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            then.accept(new Target(online.getUniqueId(), online.getName()));
            return;
        }
        PlayerLookup.find(this.players, name)
                .whenComplete((found, error) -> this.scheduler.runOn(
                        viewer,
                        () -> {
                            if (error != null) {
                                this.messages.send(viewer, "common.database-unavailable");
                            } else if (found.isEmpty()) {
                                this.messages.send(viewer, "stats.never-joined", name);
                            } else {
                                then.accept(new Target(
                                        UUID.fromString(found.get().getUuid()),
                                        found.get().getName()));
                            }
                        },
                        null));
    }

    private void openWindow(Player viewer, Target target, ItemContainer container) {
        new InvseeWindow(
                        viewer,
                        target,
                        container,
                        viewer.hasPermission(MODIFY_PERMISSION),
                        this.access,
                        this.scheduler,
                        this.messages)
                .open();
    }

    // region Log
    private void showLog(Player viewer, Target target, int page) {
        this.access
                .log(viewer, target.uuid(), (page - 1) * LOG_PAGE_SIZE, LOG_PAGE_SIZE + 1)
                .thenAccept(entries -> {
                    if (entries == null) {
                        this.messages.send(viewer, "common.database-unavailable");
                    } else if (entries.isEmpty()) {
                        this.messages.send(viewer, "invsee.log.empty", target.name());
                    } else {
                        viewer.sendMessage(new ChatList(this.messages)
                                .title(this.messages.text("invsee.log.header", target.name(), page)));
                        entries.stream().limit(LOG_PAGE_SIZE).forEach(entry -> this.showEntry(viewer, entry));
                        if (entries.size() > LOG_PAGE_SIZE) {
                            viewer.sendMessage(this.messages
                                    .text("invsee.log.more", target.name(), page + 1)
                                    .clickEvent(
                                            ClickEvent.runCommand("/invsee " + target.name() + " log " + (page + 1))));
                        }
                    }
                });
    }

    private void showEntry(Player viewer, LogEntry entry) {
        Component place = entry.container() == ItemContainer.ENDER_CHEST
                ? this.messages.text("invsee.log.ender")
                : Component.text(entry.group());
        this.messages.send(
                viewer,
                switch (entry.state()) {
                    case APPLIED -> "invsee.log.applied";
                    case PENDING -> "invsee.log.pending";
                    case SKIPPED -> "invsee.log.skipped";
                },
                LOG_TIME.format(entry.time()),
                entry.editor(),
                place,
                this.describe(entry.before()),
                this.describe(entry.after()));
    }

    private Component describe(@Nullable ItemStack item) {
        if (item == null) return this.messages.text("invsee.log.nothing");
        return this.messages
                .text("invsee.log.item", item.getAmount(), item.effectiveName())
                .hoverEvent(item.asHoverEvent());
    }
    // endregion

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.player("spieler")
                .then(nodes.literal(ENDER))
                .then(nodes.literal(LOG).then(nodes.integer("seite", 1, MAX_LOG_PAGE))));
    }
}
