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

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Team;
import org.jspecify.annotations.Nullable;

/**
 * Shows the names where Minecraft builds the text: tab list, above the head and the chat without a chat plugin. Whoever has
 * neither a style nor a party is left alone. On the player's thread.
 */
final class NameDisplay {

    /** What a player was given; null is what Minecraft shows itself. */
    private record Shown(
            @Nullable Component inChat, @Nullable Component inList) {}

    private static final Shown USUAL = new Shown(null, null);

    private final PlayerNames names;

    /** Null without scoreboards (Folia). */
    private final @Nullable NameTeams teams;

    private final Map<UUID, Shown> shown = new ConcurrentHashMap<>();

    NameDisplay(PlayerNames names, @Nullable NameTeams teams) {
        this.names = names;
        this.teams = teams;
    }

    /** Sends something only if it has changed. */
    void update(Player player) {
        UUID id = player.getUniqueId();
        Optional<Team> otherTeam =
                this.teams == null ? Optional.empty() : this.teams.update(player, this.names.teamColor(id));
        Shown now = this.names.isSpecial(id) ? special(player, otherTeam) : plain(player, otherTeam);
        Shown before = this.shown.put(id, now);
        if (now.equals(before == null ? USUAL : before)) return;
        player.displayName(now.inChat());
        player.playerListName(now.inList());
    }

    /** The color above the head comes from a team, which would color the name in the tab list as well. */
    private Shown plain(Player player, Optional<Team> otherTeam) {
        boolean colored = this.names.teamColor(player.getUniqueId()).isPresent();
        return this.teams != null && colored && otherTeam.isEmpty()
                ? new Shown(null, Component.text(player.getName(), NamedTextColor.WHITE))
                : USUAL;
    }

    private Shown special(Player player, Optional<Team> otherTeam) {
        Component name = this.names.withParty(player);
        return new Shown(name, otherTeam.map(team -> inTeam(team, name)).orElse(name));
    }

    /** A name of its own in the tab list hides what the team says, e.g. that the player is AFK. */
    private static Component inTeam(Team team, Component name) {
        Component colored = team.hasColor() ? name.colorIfAbsent(team.color()) : name;
        return Component.textOfChildren(team.prefix(), colored, team.suffix());
    }

    void forget(Player player) {
        this.shown.remove(player.getUniqueId());
        if (this.teams != null) this.teams.remove(player);
    }

    void clearTeams() {
        if (this.teams != null) this.teams.removeAll();
    }
}
