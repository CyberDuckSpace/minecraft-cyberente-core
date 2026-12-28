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

import java.util.Optional;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/**
 * Colors the names above the heads, for which Minecraft only has teams. They are on the main scoreboard, CyberEnte-Space
 * copies them for players with a sidebar. A player can only be in one team, so whoever is in another one (AFK, {@code
 * /team}) keeps it. Each player has a team of his own: players of one team do not hit each other with sweeping swords.
 * Not on Folia. On the main thread.
 */
final class NameTeams {

    private static final String PREFIX = "cyberente_name_";

    /**
     * Brings the color up to date.
     *
     * @return the team of someone else the player is in
     */
    Optional<Team> update(Player player, Optional<NamedTextColor> color) {
        Scoreboard board = board();
        Team current = board.getEntryTeam(player.getName());
        if (current != null && !isOwn(current)) return Optional.of(current);
        if (color.isEmpty()) {
            if (current != null) current.unregister();
            return Optional.empty();
        }
        Team team = current == null ? join(board, player) : current;
        if (!team.hasColor() || !team.color().equals(color.get())) team.color(color.get());
        return Optional.empty();
    }

    private static Team join(Scoreboard board, Player player) {
        // Still there if the player was in another team in the meantime
        Team existing = board.getTeam(PREFIX + player.getName());
        Team team = existing == null ? board.registerNewTeam(PREFIX + player.getName()) : existing;
        team.addEntry(player.getName());
        return team;
    }

    void remove(Player player) {
        Team team = board().getTeam(PREFIX + player.getName());
        if (team != null) team.unregister();
    }

    /** Also those a crash has left behind: the server saves teams. */
    void removeAll() {
        board().getTeams().stream().filter(NameTeams::isOwn).forEach(Team::unregister);
    }

    private static boolean isOwn(Team team) {
        return team.getName().startsWith(PREFIX);
    }

    private static Scoreboard board() {
        return Bukkit.getScoreboardManager().getMainScoreboard();
    }
}
