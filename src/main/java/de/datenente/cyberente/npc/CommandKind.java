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

import de.datenente.cyberente.messages.Messages;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * An NPC that runs a command. The command is only in {@link NpcsFile} and is written by an admin; the one thing a player
 * adds is his name, and only if it cannot mean anything else.
 */
final class CommandKind implements NpcKind {

    private static final String PLAYER = "{player}";

    /** Names of Mojang, maybe with the dot of Floodgate. Without a login a player could be called {@code @a}. */
    private static final Pattern SAFE_NAME = Pattern.compile("\\.?[A-Za-z0-9_]{1,16}");

    private final String id;
    private final @Nullable String permission;
    private final Messages messages;
    private final BiConsumer<Player, String> runner;

    /**
     * @param permission what an admin needs to choose this kind
     * @param runner gets who has clicked and the command without the slash, on the player's thread
     */
    CommandKind(String id, @Nullable String permission, Messages messages, BiConsumer<Player, String> runner) {
        this.id = id;
        this.permission = permission;
        this.messages = messages;
        this.runner = runner;
    }

    @Override
    public String id() {
        return this.id;
    }

    @Override
    public Optional<String> permission() {
        return Optional.ofNullable(this.permission);
    }

    @Override
    public boolean needsTarget() {
        return true;
    }

    @Override
    public Optional<String> findTarget(String typed) {
        String command = typed.strip();
        if (command.startsWith("/")) command = command.substring(1).strip();
        return command.isEmpty() ? Optional.empty() : Optional.of(command);
    }

    @Override
    public NpcLook look(String command) {
        Component name = this.messages.text("npc.command.name");
        return new NpcLook(name, this.messages.text("npc.command.description"), null);
    }

    @Override
    public void click(Player player, String command) {
        fill(command, player.getName())
                .ifPresentOrElse(
                        filled -> this.runner.accept(player, filled),
                        () -> this.messages.send(player, "npc.command.bad-name"));
    }

    /** Empty if the command has the name of the player and that one is not safe. */
    static Optional<String> fill(String command, String playerName) {
        if (!command.contains(PLAYER)) return Optional.of(command);
        if (!SAFE_NAME.matcher(playerName).matches()) return Optional.empty();
        return Optional.of(command.replace(PLAYER, playerName));
    }
}
