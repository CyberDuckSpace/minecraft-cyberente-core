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
package de.datenente.cyberente.network;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Sends players to another server. Their client gets the address and connects there on its own; here they quit like
 * always, so everything is saved the usual way. Nothing is taken along.
 */
final class ServerSwitch {

    private final NetworkSettings settings;
    private final @Nullable NetworkLink link;
    private final BedrockPlayers bedrockPlayers;
    private final BooleanSupplier movesBedrock;
    private final Messages messages;
    private final SwitchEffect effect;
    private final BiConsumer<Player, String> onSwitch;

    /**
     * @param link null if the network is off
     * @param movesBedrock whether Geyser on this server tells Bedrock clients their address
     * @param onSwitch told when a player is on the way because of {@link #switchTo}
     */
    ServerSwitch(
            NetworkSettings settings,
            @Nullable NetworkLink link,
            BedrockPlayers bedrockPlayers,
            BooleanSupplier movesBedrock,
            Messages messages,
            SwitchEffect effect,
            BiConsumer<Player, String> onSwitch) {
        this.settings = settings;
        this.link = link;
        this.bedrockPlayers = bedrockPlayers;
        this.movesBedrock = movesBedrock;
        this.messages = messages;
        this.effect = effect;
        this.onSwitch = onSwitch;
    }

    /** On the player's thread. Tells the player if it is not possible. */
    void switchTo(Player player, String server) {
        if (target(player, server, 0) != null && begin(player, server)) this.onSwitch.accept(player, server);
    }

    /**
     * Like {@link #switchTo} for somebody who goes with another player.
     *
     * @param ahead players who get their places there first
     * @return false if it is not possible
     */
    boolean bringAlong(Player player, String server, int ahead) {
        if (target(player, server, ahead) == null) return false;
        begin(player, server);
        return true;
    }

    /** @return false if the player is on the way already */
    private boolean begin(Player player, String server) {
        if (!this.settings.switchEffect()) {
            this.messages.send(player, "network.switch.start", ServerNames.shown(server));
            transfer(player, server);
            return true;
        }
        boolean started = this.effect.play(
                player,
                this.messages.text("network.switch.title", ServerNames.shown(server)),
                () -> transfer(player, server));
        if (started) this.messages.send(player, "network.switch.start", ServerNames.shown(server));
        return started;
    }

    private void transfer(Player player, String server) {
        // Asked again: the server can have stopped during the effect
        NetworkServer target = target(player, server, 0);
        if (target != null) player.transfer(target.java().host(), target.java().port());
    }

    /** Null if the player cannot go there; the player is told why. */
    private @Nullable NetworkServer target(Player player, String server, int ahead) {
        NetworkServer target = find(server);
        Optional<SwitchProblem> problem = problem(player, target, ahead);
        if (problem.isEmpty()) return target;
        this.messages.send(player, problem.get().messageKey(), ServerNames.shown(server));
        return null;
    }

    private @Nullable NetworkServer find(String name) {
        if (this.link == null) return null;
        return this.link.servers().stream()
                .filter(server -> server.name().equals(name))
                .findFirst()
                .orElse(null);
    }

    private Optional<SwitchProblem> problem(Player player, @Nullable NetworkServer target, int ahead) {
        if (this.link == null || !this.settings.switching()) return Optional.of(SwitchProblem.DISABLED);
        if (!this.link.isReady()) return Optional.of(SwitchProblem.UNAVAILABLE);
        boolean bedrock = this.bedrockPlayers.isBedrock(player);
        Optional<SwitchProblem> problem = SwitchProblem.of(target, this.settings.server(), bedrock, ahead);
        if (problem.isEmpty() && bedrock && !this.movesBedrock.getAsBoolean()) {
            return Optional.of(SwitchProblem.NO_BEDROCK);
        }
        return problem;
    }
}
