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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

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
        when(command.getName()).thenReturn("give");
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

    @Test
    void itemsWithANumberAreHandedOutByTheirPlugin() {
        Messages messages = mock();
        List<String> given = new ArrayList<>();
        ExtraItems items = new ExtraItems();
        items.addHandOut(
                "coin",
                () -> true,
                List.of(ExtraItems.Choice.number("wert", 1, 1000)),
                (sender, target, words, amount) -> given.add(words + " " + amount));
        CommandSender sender = mock();
        GiveSubcommand give = new GiveSubcommand(items, mock(), messages);
        List<Player> targets = List.of(mock(), mock());
        give.give(sender, targets, List.of("cyberente:coin", "250", "2"));
        assertEquals(List.of("{wert=250} 2", "{wert=250} 2"), given);
        give.give(sender, targets, List.of("cyberente:coin", "250", "65"));
        verify(messages).send(sender, "give.amount", GiveSubcommand.MAX_AMOUNT);
        assertEquals(2, given.size());
        assertTrue(items.all().isEmpty(), "a copy of it would be worth nothing");
    }

    @Test
    void giveReadsTheVariantAndTheAmount() {
        Messages messages = mock();
        List<Map<String, String>> made = new ArrayList<>();
        ExtraItems items = new ExtraItems();
        items.addVariants("car", () -> true, CHOICES, words -> {
            made.add(words);
            return mock(ItemStack.class);
        });
        when(messages.raw("command.give.usage")).thenReturn("/give \u2026");
        CommandSender sender = mock();
        GiveSubcommand give = new GiveSubcommand(items, mock(), messages);
        give.give(sender, List.of(), List.of("cyberente:car", "van", "RED", "80", "3"));
        give.give(sender, List.of(), List.of("cyberente:car", "3"));
        assertEquals(List.of(Map.of("model", "van", "color", "red", "kmh", "80"), Map.of()), made);
        give.give(sender, List.of(), List.of("cyberente:car", "red", "3", "4"));
        verify(messages).send(sender, "common.usage", "/give \u2026");
        assertEquals(2, made.size());
    }

    @Test
    void anUnknownItemIsNamedWithoutAListOfAllItems() {
        Messages messages = mock();
        ExtraItems items = new ExtraItems();
        items.add("off", () -> false, () -> mock(ItemStack.class));
        CommandSender sender = mock();
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            ItemFactory factory = mock();
            when(factory.createItemStack(anyString())).thenThrow(new IllegalArgumentException());
            bukkit.when(Bukkit::getItemFactory).thenReturn(factory);
            new GiveSubcommand(items, mock(), messages).give(sender, List.of(), List.of("cyberente:off"));
        }
        verify(messages).send(sender, "give.not-found");
    }

    // region Messages
    private final Messages messages = mock();
    private final CommandSender console = mock();
    private final Component diamond = Component.translatable("item.minecraft.diamond");

    private static Player named(String name) {
        Player player = mock();
        when(player.getName()).thenReturn(name);
        return player;
    }

    private void giveDiamonds(CommandSender sender, Player... targets) {
        ItemStack item = mock();
        when(item.getMaxStackSize()).thenReturn(64);
        when(item.effectiveName()).thenReturn(this.diamond);
        ExtraItems items = new ExtraItems();
        items.add("diamond", () -> true, () -> item);
        new GiveSubcommand(items, mock(), this.messages)
                .give(sender, List.of(targets), List.of("cyberente:diamond", "3"));
    }

    @Test
    void senderAndReceiverReadOneLineEach() {
        Player anna = named("Anna");
        giveDiamonds(this.console, anna);
        verify(this.messages).send(this.console, "give.given", 3, this.diamond, "Anna");
        verify(this.messages).send(anna, "give.received", 3, this.diamond);
        verifyNoMoreInteractions(this.messages);
    }

    @Test
    void whoGivesToThemselvesReadsItOnce() {
        Player anna = named("Anna");
        giveDiamonds(anna, anna);
        verify(this.messages).send(anna, "give.received", 3, this.diamond);
        verifyNoMoreInteractions(this.messages);
    }

    @Test
    void severalReceiversAreOneLineWithTheirNumber() {
        Player anna = named("Anna");
        Player bert = named("Bert");
        giveDiamonds(anna, anna, bert);
        verify(this.messages).send(anna, "give.given-many", 3, this.diamond, 2);
        verify(this.messages).send(bert, "give.received", 3, this.diamond);
        verifyNoMoreInteractions(this.messages);
    }
    // endregion
}
