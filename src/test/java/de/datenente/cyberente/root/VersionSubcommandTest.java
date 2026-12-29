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
package de.datenente.cyberente.root;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import de.datenente.cyberente.messages.Messages;
import java.util.Map;
import java.util.Optional;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class VersionSubcommandTest {

    @Test
    void listsOnlyThePluginsThatRunAndTheServer() {
        Messages messages = mock(Messages.class);
        CommandSender sender = mock(CommandSender.class);
        Map<String, String> running = Map.of("CyberEnte-Core", "3.1.1", "CyberEnte-Space", "0.2.3");
        VersionSubcommand command = new VersionSubcommand(
                "space", "", name -> Optional.ofNullable(running.get(name)), "Paper 26.3", messages);

        command.execute(sender, new String[] {"version"});

        InOrder order = inOrder(messages);
        order.verify(messages).text("version.header");
        order.verify(messages).send(sender, "version.line", "CyberEnte-Core", "3.1.1");
        order.verify(messages).send(sender, "version.line", "CyberEnte-Space", "0.2.3");
        order.verify(messages).send(sender, "version.server", "Paper 26.3");
        verify(messages, never()).send(sender, "version.line", "CyberEnte", "3.1.1");
    }
}
