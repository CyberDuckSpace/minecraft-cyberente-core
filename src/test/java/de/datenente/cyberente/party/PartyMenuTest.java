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
package de.datenente.cyberente.party;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuAnswers;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.Whereabouts;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** {@code /party list}. */
class PartyMenuTest {

    private final PartyMember leader = PartyRulesTest.member("Lea", PartyRole.LEADER);
    private final PartyMember member = PartyRulesTest.member("Mia", PartyRole.MEMBER);
    private final PartyBook book = mock(PartyBook.class);
    private final PartyControl control = mock(PartyControl.class);
    private final Whereabouts whereabouts = mock(Whereabouts.class);
    private final Menus menus = mock(Menus.class);
    private final Player player = mock(Player.class);
    private PartyMenu menu;

    @BeforeEach
    void setUp() {
        Messages messages = Messages.bundled(Logger.getLogger(PartyMenuTest.class.getName()));
        this.menu = new PartyMenu(
                this.book,
                mock(PartyActions.class),
                this.control,
                this.whereabouts,
                mock(Network.class),
                this.menus,
                new PlayerNames(messages, id -> false, id -> Optional.empty()),
                messages);
        Party party = PartyRulesTest.party(this.member, this.leader);
        when(this.book.of(any())).thenReturn(Optional.of(party));
        when(this.whereabouts.serverOf(any())).thenReturn(Optional.empty());
        when(this.control.isReady(this.player)).thenReturn(true);
        when(this.control.describe(any(PartyMember.class)))
                .thenAnswer(
                        call -> Component.text(call.<PartyMember>getArgument(0).name()));
        when(this.player.hasPermission(Parties.PERMISSION)).thenReturn(true);
    }

    private void is(PartyMember who) {
        when(this.player.getUniqueId()).thenReturn(who.id());
    }

    private Menu shown() {
        ArgumentCaptor<Menu> menu = ArgumentCaptor.forClass(Menu.class);
        verify(this.menus, atLeastOnce()).show(eq(this.player), menu.capture());
        return menu.getValue();
    }

    private void click(int button) {
        this.shown().buttons().get(button).onClick().accept(this.player, MenuAnswers.NONE);
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    private List<String> labels() {
        return this.shown().buttons().stream()
                .map(button -> plain(button.label()))
                .toList();
    }

    @Test
    void theLeaderIsFirstAndManagesTheOthers() {
        this.is(this.leader);
        this.menu.openMembers(this.player);
        assertEquals("Mitglieder der Party (2/8)", plain(this.shown().title()));
        assertEquals(List.of("Lea", "Mia"), this.labels());
        this.click(1);
        assertEquals(List.of("Zum Co-Leiter machen", "Leitung übergeben", "Hinauswerfen"), this.labels());
    }

    @Test
    void aMemberComesToTheMainMenu() {
        this.is(this.member);
        this.menu.openMembers(this.player);
        this.click(0);
        assertEquals("Party", plain(this.shown().title()));
    }

    @Test
    void anOldMenuNeedsThePermission() {
        this.is(this.leader);
        this.menu.openMembers(this.player);
        when(this.player.hasPermission(Parties.PERMISSION)).thenReturn(false);
        this.click(1);
        assertEquals(List.of("Lea", "Mia"), this.labels());
        verify(this.control, never()).withMember(any(), any(), any());
    }
}
