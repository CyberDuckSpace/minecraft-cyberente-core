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
package de.datenente.cyberente.summon;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.items.ExtraRegistry;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /summon cyberente:<id> [amount]}: what the plugins add appears where the player looks, in addition to the entities of
 * Minecraft. Register it with {@code BrigadierCommands#extend}, otherwise those would be gone.
 */
public final class SummonCommand extends Command implements TreeCommand {

    static final String PERMISSION = "cyberente.summon";
    static final String NAMESPACE = "cyberente:";

    /** Enough for a test, too few to slow down the server. */
    static final int MAX_AMOUNT = 20;

    private static final int REACH = 30;

    private final ExtraRegistry<Consumer<Location>> things;
    private final TaskScheduler scheduler;
    private final Messages messages;

    public SummonCommand(ExtraRegistry<Consumer<Location>> things, TaskScheduler scheduler, Messages messages) {
        super("summon", messages.raw("command.summon.description"), messages.raw("command.summon.usage"), List.of());
        this.setPermission(PERMISSION);
        this.things = things;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "summon.players-only");
            return true;
        }
        OptionalInt amount = args.length == 2 ? amount(args[1]) : OptionalInt.of(1);
        if (args.length < 1 || args.length > 2 || amount.isEmpty()) {
            this.messages.send(sender, "summon.usage", names());
            return true;
        }
        String id = withoutNamespace(args[0].toLowerCase(Locale.ROOT));
        Optional<Consumer<Location>> thing = this.things.find(id);
        if (thing.isEmpty()) {
            this.messages.send(sender, "summon.unknown", names());
            return true;
        }
        spawn(player, id, thing.get(), amount.getAsInt());
        return true;
    }

    private void spawn(Player player, String id, Consumer<Location> thing, int amount) {
        // Folia: only the thread of the player may look, only that of the place may spawn
        this.scheduler.runOn(
                player,
                () -> {
                    Location place = place(player);
                    this.scheduler.runAt(place, () -> {
                        for (int count = 0; count < amount; count++) thing.accept(place.clone());
                    });
                    this.messages.send(player, "summon.done", amount, NAMESPACE + id);
                },
                null);
    }

    /** On the block the player looks at, otherwise where they stand. */
    private static Location place(Player player) {
        Block target = player.getTargetBlockExact(REACH);
        Location place =
                target == null ? player.getLocation() : target.getLocation().add(0.5, 1, 0.5);
        place.setYaw(player.getYaw() + 180);
        place.setPitch(0);
        return place;
    }

    static OptionalInt amount(String word) {
        try {
            int amount = Integer.parseInt(word);
            return amount >= 1 && amount <= MAX_AMOUNT ? OptionalInt.of(amount) : OptionalInt.empty();
        } catch (NumberFormatException exception) {
            return OptionalInt.empty();
        }
    }

    static String withoutNamespace(String id) {
        return id.startsWith(NAMESPACE) ? id.substring(NAMESPACE.length()) : id;
    }

    private String names() {
        List<String> available = this.things.available();
        return available.isEmpty()
                ? this.messages.raw("summon.none")
                : String.join(", ", available.stream().map(id -> NAMESPACE + id).toList());
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        List<String> ids = this.things.ids().stream().map(id -> NAMESPACE + id).toList();
        nodes.acceptOwnIds(nodes.choices(root, ids, nodes.integer("anzahl", 1, MAX_AMOUNT)));
    }
}
