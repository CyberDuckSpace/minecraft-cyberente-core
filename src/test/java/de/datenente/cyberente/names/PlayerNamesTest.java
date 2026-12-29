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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.party.Party;
import de.datenente.cyberente.party.PartyMember;
import de.datenente.cyberente.party.PartyRole;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class PlayerNamesTest {

    private static final UUID LEA = UUID.randomUUID();
    private static final UUID TOM = UUID.randomUUID();
    private static final NameStyle RED = new NameStyle("<red>");

    private Optional<Party> party = Optional.empty();
    private boolean hidden;
    private final PlayerNames names = new PlayerNames(
            Messages.bundled(Logger.getLogger(PlayerNamesTest.class.getName())),
            player -> this.hidden,
            player -> this.party);
    private final Player lea = mock(Player.class);

    PlayerNamesTest() {
        when(this.lea.getUniqueId()).thenReturn(LEA);
        when(this.lea.getName()).thenReturn("Lea");
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    private static Party party(PartyMember... members) {
        return new Party(UUID.randomUUID(), List.of(members), Set.of());
    }

    @Test
    void namesWithoutAStyleHaveNoColor() {
        assertEquals(Component.text("Tom"), this.names.of(TOM, "Tom"));
        this.names.remember(this.lea, NameChoice.DEFAULT);
        assertEquals(Component.text("Lea"), this.names.of(this.lea));
        assertFalse(this.names.isSpecial(LEA));
    }

    @Test
    void theStyleShowsUntilThePlayerLeaves() {
        this.names.remember(this.lea, new NameChoice(RED, null, true));
        assertEquals(RED.on("Lea"), this.names.of(this.lea));
        assertEquals(Optional.of(NamedTextColor.RED), this.names.teamColor(LEA));
        this.names.forget(LEA);
        assertEquals(Component.text("Lea"), this.names.of(this.lea));
    }

    @Test
    void theColorAboveTheHeadIsAChoiceOfItsOwn() {
        this.names.remember(this.lea, new NameChoice(RED, NamedTextColor.AQUA, true));
        assertEquals(Optional.of(NamedTextColor.AQUA), this.names.teamColor(LEA));
        assertEquals(RED.on("Lea"), this.names.of(this.lea));

        this.names.remember(this.lea, new NameChoice(null, NamedTextColor.AQUA, true));
        assertEquals(Optional.of(NamedTextColor.AQUA), this.names.teamColor(LEA));
        assertFalse(this.names.isSpecial(LEA), "chat and tab list stay plain");
    }

    /** Lists show him as offline, and there names have no style. */
    @Test
    void theStyleDoesNotGiveAwayHiddenPlayers() {
        this.names.remember(this.lea, new NameChoice(RED, null, true));
        this.hidden = true;
        assertEquals(Component.text("Lea"), this.names.of(LEA, "Lea"));
        assertEquals(RED.on("Lea"), this.names.of(this.lea), "his own lines stay as they are");
        this.hidden = false;
        assertEquals(RED.on("Lea"), this.names.of(LEA, "Lea"));
    }

    @Test
    void thePartyMarkComesAndGoes() {
        this.names.remember(this.lea, new NameChoice(RED, null, true));
        assertEquals(this.names.of(this.lea), this.names.withParty(this.lea));

        this.party = Optional.of(party(
                new PartyMember(TOM, "Tom", PartyRole.LEADER, true),
                new PartyMember(LEA, "Lea", PartyRole.MEMBER, true)));
        Component marked = this.names.withParty(this.lea);
        assertEquals("Lea \u25C6", plain(marked));
        Component mark = marked.children().getLast();
        assertEquals(ClickEvent.runCommand("/party"), mark.clickEvent());
        String hover = plain((Component) ((HoverEvent<?>) mark.hoverEvent()).value());
        assertTrue(hover.contains("Party von Tom") && hover.contains("Mit Lea"), hover);

        this.names.remember(this.lea, new NameChoice(RED, null, false));
        assertEquals(this.names.of(this.lea), this.names.withParty(this.lea));
        this.names.remember(this.lea, NameChoice.DEFAULT);
        assertTrue(this.names.isSpecial(LEA));
        this.party = Optional.empty();
        assertFalse(this.names.isSpecial(LEA));
    }
}
