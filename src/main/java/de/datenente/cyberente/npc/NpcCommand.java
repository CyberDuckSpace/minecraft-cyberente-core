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

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.jetbrains.annotations.NotNull;

/** {@code /npc}: places, changes, lists and removes the NPCs of this server. */
final class NpcCommand extends Command implements TreeCommand {

    private static final String LIST = "list";
    private static final String TELEPORT = "tp";
    private static final String CREATE = "create";
    private static final String SET = "set";
    private static final String REMOVE = "remove";
    private static final String NAME = "name";
    private static final String SKIN = "skin";

    /** The look of the kind again. */
    private static final String DEFAULT_SKIN = "default";

    /** With the tags for colors. */
    private static final int MAX_NAME_LENGTH = 120;

    /** After a teleport the entities of the chunk come a bit later. */
    private static final long MISSING_CHECK_TICKS = 40;

    private final NpcsFile file;
    private final NpcKinds kinds;
    private final PlacedNpcs npcs;
    private final NpcClicks clicks;
    private final NpcList list;
    private final TaskScheduler scheduler;
    private final Messages messages;

    NpcCommand(
            NpcsFile file,
            NpcKinds kinds,
            PlacedNpcs npcs,
            NpcClicks clicks,
            NpcList list,
            TaskScheduler scheduler,
            Messages messages) {
        super("npc", messages.raw("command.npc.description"), messages.raw("command.npc.usage"), List.of());
        this.setPermission(Npcs.PERMISSION);
        this.file = file;
        this.kinds = kinds;
        this.npcs = npcs;
        this.clicks = clicks;
        this.list = list;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        String action = args.length == 0 ? LIST : args[0].toLowerCase(Locale.ROOT);
        List<String> rest = args.length == 0 ? List.of() : Arrays.asList(args).subList(1, args.length);
        if (action.equals(LIST)) {
            this.list.show(sender, rest.isEmpty() ? 1 : number(rest).orElse(1));
        } else if (action.equals(REMOVE) && !rest.isEmpty()) {
            withNumber(sender, rest, this::remove);
        } else if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
        } else {
            execute(player, action, rest);
        }
        return true;
    }

    private void execute(Player player, String action, List<String> rest) {
        switch (action) {
            case CREATE -> choose(player, rest).ifPresent(job -> create(player, job));
            case SET -> withLookedAt(player, id -> choose(player, rest).ifPresent(job -> set(player, id, job)));
            case REMOVE -> remove(player);
            case TELEPORT -> withNumber(player, rest, (sender, id) -> teleport(player, id));
            case NAME -> withLookedAt(player, id -> name(player, id, String.join(" ", rest)));
            case SKIN -> withLookedAt(player, id -> skin(player, id, String.join(" ", rest)));
            default -> this.messages.send(player, "common.usage", this.getUsage());
        }
    }

    // region What it does
    private record Job(NpcKind kind, String target) {}

    /** Kind and target from the words; tells the player if that is not possible. */
    private Optional<Job> choose(Player player, List<String> words) {
        Optional<NpcKinds.Choice> choice = this.kinds.parse(words);
        if (choice.isEmpty()) {
            this.messages.send(player, "npc.no-such-kind", String.join(", ", this.kinds.ids()));
            return Optional.empty();
        }
        NpcKind kind = choice.get().kind();
        String typed = choice.get().typed();
        if (!mayChoose(player, kind)) {
            this.messages.send(player, "npc.no-permission");
            return Optional.empty();
        }
        if (!kind.needsTarget()) return Optional.of(new Job(kind, ""));
        Optional<String> target = kind.findTarget(typed);
        if (target.isEmpty()) {
            if (typed.isBlank()) this.messages.send(player, "npc.needs-target", kind.id());
            else this.messages.send(player, "npc.no-such-target", typed);
        }
        return target.map(found -> new Job(kind, found));
    }

    private static boolean mayChoose(CommandSender sender, NpcKind kind) {
        return kind.permission().map(sender::hasPermission).orElse(true);
    }

    private void create(Player player, Job job) {
        this.npcs
                .create(player, job.kind(), job.target())
                .ifPresentOrElse(
                        npc -> this.messages.send(player, "npc.created", npc.number(), npc.job()),
                        () -> this.messages.send(player, "npc.not-allowed-here"));
    }

    private void set(Player player, String id, Job job) {
        this.file.change(id, npc -> npc.withKind(job.kind().id(), job.target()));
        this.file.find(id).ifPresent(npc -> this.messages.send(player, "npc.changed", npc.number(), npc.job()));
    }
    // endregion

    // region Name and look
    /** Without a name it gets that of its kind again. */
    private void name(Player player, String id, String name) {
        if (!name.isEmpty() && !isUsable(name)) {
            this.messages.send(player, "npc.name.bad", MAX_NAME_LENGTH);
            return;
        }
        this.file.change(id, npc -> npc.withName(name.isEmpty() ? null : name));
        this.messages.send(player, name.isEmpty() ? "npc.name.default" : "npc.name.changed");
    }

    private static boolean isUsable(String name) {
        if (name.length() > MAX_NAME_LENGTH) return false;
        try {
            return !PlainTextComponentSerializer.plainText()
                    .serialize(Message.STYLES.deserialize(name))
                    .isBlank();
        } catch (ParsingException ex) {
            // Old color codes with a section sign
            return false;
        }
    }

    private void skin(Player player, String id, String name) {
        Optional<NpcSkin> skin = NpcSkin.byId(name);
        if (skin.isEmpty() && !name.equalsIgnoreCase(DEFAULT_SKIN)) {
            this.messages.send(player, "npc.skin.unknown", String.join(", ", skins()));
            return;
        }
        this.file.change(id, npc -> npc.withSkin(skin.map(NpcSkin::id).orElse(null)));
        this.messages.send(player, "npc.skin.changed");
    }

    private static List<String> skins() {
        List<String> skins = new ArrayList<>(NpcSkin.ids());
        skins.addFirst(DEFAULT_SKIN);
        return skins;
    }
    // endregion

    // region Removing and going there
    private void remove(Player player) {
        Optional<String> looked = this.npcs.lookedAt(player);
        if (looked.isPresent()) {
            remove(player, looked.get());
            return;
        }
        this.clicks.removeNext(player);
        this.messages.send(player, "npc.remove-next", NpcClicks.REMOVE_TIME.toSeconds());
    }

    private void remove(CommandSender sender, String id) {
        int number = this.file.find(id).map(SavedNpc::number).orElse(0);
        String key = this.npcs.remove(id) ? "npc.removed" : "npc.not-loaded";
        this.messages.send(sender, key, number);
    }

    private void teleport(Player player, String id) {
        Optional<Location> place = this.file.find(id).flatMap(npc -> npc.place().location());
        if (place.isEmpty()) {
            this.messages.send(player, "npc.no-world");
            return;
        }
        player.teleportAsync(place.get(), TeleportCause.COMMAND)
                .thenAccept(arrived -> this.scheduler.runOnLater(
                        player,
                        () -> {
                            if (!arrived) this.messages.send(player, "npc.no-teleport");
                            else if (this.npcs.isMissing(id)) this.messages.send(player, "npc.missing");
                        },
                        null,
                        arrived ? MISSING_CHECK_TICKS : 1));
    }
    // endregion

    // region Which NPC
    private void withLookedAt(Player player, Consumer<String> action) {
        this.npcs.lookedAt(player).ifPresentOrElse(action, () -> this.messages.send(player, "npc.look-at-one"));
    }

    private void withNumber(CommandSender sender, List<String> words, BiConsumer<CommandSender, String> action) {
        number(words)
                .flatMap(this.file::idOf)
                .ifPresentOrElse(id -> action.accept(sender, id), () -> this.messages.send(sender, "npc.no-such-npc"));
    }

    private static Optional<Integer> number(List<String> words) {
        try {
            return words.size() == 1 ? Optional.of(Integer.valueOf(words.getFirst())) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }
    // endregion

    // region Tree
    /** Kinds may be added at any time, so they are no literals. */
    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.literal(LIST).then(nodes.integer("page", 1, Integer.MAX_VALUE)))
                .then(nodes.literal(TELEPORT).then(nodes.integer("number", 1, Integer.MAX_VALUE)))
                .then(nodes.literal(CREATE).then(nodes.rest("kind")))
                .then(nodes.literal(SET).then(nodes.rest("kind")))
                .then(nodes.literal(REMOVE).then(nodes.integer("number", 1, Integer.MAX_VALUE)))
                .then(nodes.literal(NAME).then(nodes.rest("text")))
                .then(nodes.choices(nodes.literal(SKIN), skins(), null));
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args) {
        if (args.length < 2 || !(args[0].equalsIgnoreCase(CREATE) || args[0].equalsIgnoreCase(SET))) return List.of();
        return this.kinds.suggest(Arrays.asList(args).subList(1, args.length), kind -> mayChoose(sender, kind));
    }
    // endregion
}
