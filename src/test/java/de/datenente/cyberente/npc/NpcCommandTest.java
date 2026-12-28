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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcCommandTest {

    private static final Logger LOGGER = Logger.getLogger(NpcCommandTest.class.getName());

    @TempDir
    Path folder;

    private final Messages messages = mock(Messages.class);
    private final PlacedNpcs npcs = mock(PlacedNpcs.class);
    private final NpcKinds kinds = new NpcKinds();
    private final Player player = mock(Player.class);
    private final CommandKind asPlayer = new CommandKind("command", null, this.messages, (clicker, command) -> {});
    private final CommandKind asConsole =
            new CommandKind("command admin", Npcs.ADMIN_PERMISSION, this.messages, (clicker, command) -> {});
    private NpcsFile file;
    private NpcCommand command;

    @BeforeEach
    void setUp() {
        this.file = new NpcsFile(LOGGER, this.folder, Runnable::run);
        this.file.add("a", "command", "spawn", new NpcPlace("world", 0, 0, 0, 0));
        this.kinds.add(this.asPlayer);
        this.kinds.add(this.asConsole);
        this.kinds.add(new FakeKind("warp", "Farm"));
        this.command = new NpcCommand(
                this.file,
                this.kinds,
                this.npcs,
                mock(NpcClicks.class),
                mock(NpcList.class),
                mock(TaskScheduler.class),
                this.messages);
        when(this.player.hasPermission(Npcs.PERMISSION)).thenReturn(true);
        when(this.npcs.create(any(), any(), anyString())).thenReturn(Optional.empty());
        when(this.npcs.lookedAt(this.player)).thenReturn(Optional.of("a"));
    }

    private void run(String line) {
        this.command.execute(this.player, "npc", line.split(" "));
    }

    @Test
    void onlyWhoMayChoosesTheConsole() {
        run("create command admin op Eve");
        run("create COMMAND Admin op Eve");
        run("set command admin op Eve");
        verify(this.npcs, never()).create(any(), any(), anyString());
        assertEquals("command spawn", this.file.find("a").orElseThrow().job());
        assertEquals(
                List.of(),
                List.of(this.command
                        .tabComplete(this.player, "npc", new String[] {"set", "command", ""})
                        .toArray()));

        when(this.player.hasPermission(Npcs.ADMIN_PERMISSION)).thenReturn(true);
        run("create command admin give {player} dirt");
        verify(this.npcs).create(this.player, this.asConsole, "give {player} dirt");
        run("set command admin say hi");
        assertEquals("command admin say hi", this.file.find("a").orElseThrow().job());
    }

    @Test
    void theCommandAdminOfAPlayerNeedsASlash() {
        run("create command /admin menu");
        verify(this.npcs).create(this.player, this.asPlayer, "admin menu");
    }

    @Test
    void takesOnlyTargetsThatExist() {
        run("create warp hof");
        run("create warp");
        run("create shop");
        verify(this.npcs, never()).create(any(), any(), anyString());
        run("create warp farm");
        verify(this.npcs).create(this.player, this.kinds.find("warp").orElseThrow(), "Farm");
    }

    @Test
    void namesAndSkins() {
        run("name <gold>Tor");
        run("skin zuri");
        assertEquals("<gold>Tor", this.file.find("a").orElseThrow().name());
        assertEquals("zuri", this.file.find("a").orElseThrow().skin());
        run("name <gold>");
        run("name " + "x".repeat(121));
        run("skin herobrine");
        assertEquals("<gold>Tor", this.file.find("a").orElseThrow().name());
        assertEquals("zuri", this.file.find("a").orElseThrow().skin());
        run("name");
        run("skin default");
        assertEquals(null, this.file.find("a").orElseThrow().name());
        assertEquals(null, this.file.find("a").orElseThrow().skin());
    }
}
