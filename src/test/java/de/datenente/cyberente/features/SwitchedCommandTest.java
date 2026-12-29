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
package de.datenente.cyberente.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class SwitchedCommandTest {

    final List<String> runs = new ArrayList<>();
    final CommandSender sender = mock(CommandSender.class);
    boolean enabled = true;

    final SwitchedCommand command = new SwitchedCommand(
            new Command("home", "Homes", "/home", List.of("h")) {
                @Override
                public boolean execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
                    SwitchedCommandTest.this.runs.add(String.join(" ", args));
                    return true;
                }
            },
            () -> this.enabled);

    @Test
    void looksLikeTheCommand() {
        assertEquals("home", this.command.getName());
        assertEquals("Homes", this.command.getDescription());
        assertEquals("/home", this.command.getUsage());
        assertEquals(List.of("h"), this.command.getAliases());
    }

    @Test
    void nobodyMayUseItWhileItIsOff() {
        when(this.sender.hasPermission(anyString())).thenReturn(true);
        assertTrue(this.command.testPermissionSilent(this.sender));
        this.command.execute(this.sender, "home", new String[] {"set", "a"});
        assertEquals(List.of("set a"), this.runs);

        this.enabled = false;
        this.command.permissionMessage(Component.empty());
        assertFalse(this.command.testPermissionSilent(this.sender));
        this.command.execute(this.sender, "home", new String[] {"set", "b"});
        assertEquals(List.of("set a"), this.runs);
    }
}
