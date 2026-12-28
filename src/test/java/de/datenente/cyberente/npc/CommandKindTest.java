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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.messages.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CommandKindTest {

    private final List<String> run = new ArrayList<>();
    private final CommandKind kind = new CommandKind(
            "command",
            null,
            Messages.bundled(Logger.getLogger(CommandKindTest.class.getName())),
            (player, command) -> this.run.add(command));

    private void click(String name, String command) {
        Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        this.kind.click(player, command);
    }

    @Test
    void putsTheNameIn() {
        click("Anna_1", "give {player} diamond");
        click(".Bernd", "tell {player} {player}");
        assertEquals(List.of("give Anna_1 diamond", "tell .Bernd .Bernd"), this.run);
    }

    @ParameterizedTest
    @ValueSource(strings = {"@a", "@e[type=item]", "a b", "*", "a\"b", "{player}", "", "..", "x;op", "Ann\u00e4"})
    void aNameThatMeansSomethingElseRunsNothing(String name) {
        click(name, "give {player} diamond");
        assertEquals(List.of(), this.run);
        click(name, "say hi");
        assertEquals(List.of("say hi"), this.run, "without the name everybody may click");
    }

    @Test
    void takesCommandsWithAndWithoutSlash() {
        assertEquals(Optional.of("spawn"), this.kind.findTarget("/spawn"));
        assertEquals(Optional.of("say  a"), this.kind.findTarget("say  a "));
        assertEquals(Optional.empty(), this.kind.findTarget("/ "));
        assertEquals(Optional.empty(), this.kind.findTarget(""));
    }
}
