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
package de.datenente.cyberente.servertest;

import de.datenente.cyberente.core.CyberEnteCore;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/** The own name in {@code /settings}, with a player without a client. */
final class NameChecks {

    private static final String STYLE = "Aussehen deines Namens";
    private static final String HEAD = "Farbe über deinem Kopf";
    private static final String PARTY = "Party am Namen zeigen";

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final Command command;

    NameChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
        this.command = core.getCommands().stream()
                .filter(command -> command.getName().equals("settings"))
                .findFirst()
                .orElseThrow();
    }

    void run() {
        this.test.check("a player chooses how his name looks", this::choosesAStyle);
        this.test.check("the mark of a party can be switched off", this::hidesTheParty);
        if (this.core.getPlatform().supportsScoreboards()) {
            this.test.check("the name above the head leaves other teams alone", this::leavesOtherTeamsAlone);
            this.test.check("the name above the head has a color of its own", this::colorsOnlyAboveTheHead);
        } else {
            this.test.skip("the name above the head", "Folia has no scoreboard teams");
        }
    }

    private FakePlayer open() throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        this.test.onServer(() -> this.command.execute(player.player(), "settings", new String[] {"menu", "chat"}));
        return player;
    }

    private void choose(FakePlayer player, String style) throws Exception {
        player.click(player.line(STYLE));
        CoreServerTest.eventually(() -> player.lastMessage().contains("(Rot)"), "no styles");
        if (!player.lastMessage().contains(style)) {
            player.click(player.line("Seite 2"));
            CoreServerTest.eventually(() -> player.lastMessage().contains(style), "no style " + style);
        }
        player.click(player.line(style));
        CoreServerTest.eventually(() -> player.lastMessage().contains(STYLE + ": Fake"), "no settings after it");
    }

    private void choosesAStyle() throws Exception {
        FakePlayer player = open();
        Component plain = Component.text("Fake");
        CoreServerTest.isTrue(this.core.getPlayerNames().of(player.player()).equals(plain), "not plain at first");
        choose(player, "(Rot)");
        Component red = this.core.getPlayerNames().of(player.player());
        CoreServerTest.isTrue(NamedTextColor.RED.equals(red.color()) || hasRedChild(red), "not red: " + red);
        CoreServerTest.isTrue(red.equals(player.listName()) && red.equals(player.displayName()), "not in the tab list");
        // Not all of them are on one page of the chat
        choose(player, "Regenbogen");
        Component rainbow = this.core.getPlayerNames().of(player.player());
        CoreServerTest.isTrue(!rainbow.equals(red) && !rainbow.equals(plain), "no rainbow: " + rainbow);
        choose(player, "Standard");
        CoreServerTest.isTrue(this.core.getPlayerNames().of(player.player()).equals(plain), "not plain again");
        CoreServerTest.isTrue(player.listName() == null && player.displayName() == null, "still in the tab list");
    }

    private static boolean hasRedChild(Component text) {
        return text.children().stream().anyMatch(child -> NamedTextColor.RED.equals(child.color()));
    }

    private void hidesTheParty() throws Exception {
        FakePlayer player = open();
        CoreServerTest.isTrue(player.lastMessage().contains(PARTY + ": an"), player.lastMessage());
        player.click(player.line(PARTY));
        CoreServerTest.eventually(() -> player.lastMessage().contains(PARTY + ": aus"), "not switched off");
        player.click(player.line(PARTY));
        CoreServerTest.eventually(() -> player.lastMessage().contains(PARTY + ": an"), "not switched on");
    }

    private void leavesOtherTeamsAlone() throws Exception {
        FakePlayer player = open();
        choose(player, "(Rot)");
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team own = this.test.onServer(() -> board.getEntryTeam("Fake"));
        CoreServerTest.isTrue(own != null && NamedTextColor.RED.equals(own.color()), "no red team");
        this.test.onServer(() -> {
            Team afk = board.registerNewTeam("afk");
            afk.prefix(Component.text("[AFK] "));
            afk.addEntry("Fake");
            return true;
        });
        choose(player, "(Gelb)");
        String team = this.test.onServer(() -> board.getEntryTeam("Fake").getName());
        CoreServerTest.isTrue(team.equals("afk"), "took the player out of " + team);
        CoreServerTest.isTrue(FakePlayer.plain(player.listName()).equals("[AFK] Fake"), "hides the other team");
        this.test.onServer(() -> {
            board.getTeam("afk").unregister();
            return true;
        });
        choose(player, "(Gelb)");
        CoreServerTest.isTrue(
                NamedTextColor.YELLOW.equals(
                        this.test.onServer(() -> board.getEntryTeam("Fake").color())),
                "not yellow");
        choose(player, "Standard");
        TimeUnit.MILLISECONDS.sleep(100);
        CoreServerTest.isTrue(this.test.onServer(() -> board.getTeams().isEmpty()), "teams stay behind");
    }

    private void colorsOnlyAboveTheHead() throws Exception {
        FakePlayer player = open();
        chooseHead(player, "(Hellblau)");
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        CoreServerTest.eventually(
                () -> board.getEntryTeam("Fake") != null
                        && NamedTextColor.AQUA.equals(board.getEntryTeam("Fake").color()),
                "not aqua above the head");
        CoreServerTest.isTrue(player.displayName() == null, "the chat has a color");
        CoreServerTest.isTrue(
                Component.text("Fake", NamedTextColor.WHITE).equals(player.listName()), "the tab list has a color");
        choose(player, "(Rot)");
        CoreServerTest.isTrue(
                NamedTextColor.AQUA.equals(
                        this.test.onServer(() -> board.getEntryTeam("Fake").color())),
                "the style changed the color above the head");
        chooseHead(player, "wie der Name");
        CoreServerTest.eventually(
                () -> NamedTextColor.RED.equals(board.getEntryTeam("Fake").color()),
                "not the color of the style again");
        choose(player, "Standard");
        TimeUnit.MILLISECONDS.sleep(100);
        CoreServerTest.isTrue(this.test.onServer(() -> board.getTeams().isEmpty()), "a team stays behind");
    }

    private void chooseHead(FakePlayer player, String color) throws Exception {
        player.click(player.line(HEAD));
        CoreServerTest.eventually(() -> player.lastMessage().contains(color), "no colors");
        player.click(player.line(color));
        CoreServerTest.eventually(() -> player.lastMessage().contains(STYLE + ": Fake"), "no settings after it");
    }
}
