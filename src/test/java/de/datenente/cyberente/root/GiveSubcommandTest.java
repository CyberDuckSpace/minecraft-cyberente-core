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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.items.ExtraItems;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.command.Command;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GiveSubcommandTest {

    /** "classic" is a car and a horn. */
    private static final List<ExtraItems.Choice> CHOICES = List.of(
            ExtraItems.Choice.listed("model", List.of("classic", "van")),
            ExtraItems.Choice.listed("color", List.of("red", "blue")),
            ExtraItems.Choice.of("horn", List.of("classic", "siren")),
            ExtraItems.Choice.number("kmh", 5, 100));

    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
    private LiteralCommandNode<CommandSourceStack> car;

    @BeforeEach
    void tree() {
        Command command = mock(Command.class);
        when(command.getName()).thenReturn("item");
        Nodes nodes = new Nodes(command);
        this.car = this.dispatcher.register(GiveSubcommand.addChoices(
                nodes.literal("car"), nodes, CHOICES, nodes.literal("player").build()));
    }

    /** Whether the whole input is a command. */
    private boolean fits(String input) {
        ParseResults<CommandSourceStack> parsed = this.dispatcher.parse(input, mock(CommandSourceStack.class));
        return !parsed.getReader().canRead();
    }

    @Test
    void eachChoiceCanBeLeftOut() {
        assertTrue(fits("car player"));
        assertTrue(fits("car van blue siren 80 player"));
        assertTrue(fits("car classic classic player"));
        assertTrue(fits("car red 80 player"));
        assertFalse(fits("car blue van player"));
        assertFalse(fits("car 101 player"));
    }

    @Test
    void aWordOfTwoChoicesMakesNoLoop() {
        // Would never end with a node that is its own child; Paper asks for it, too
        this.car.hashCode();
        assertEquals(
                Set.of("classic", "van", "red", "blue", "siren", "kmh", "player"),
                this.car.getChildren().stream().map(CommandNode::getName).collect(Collectors.toSet()));
    }
}
