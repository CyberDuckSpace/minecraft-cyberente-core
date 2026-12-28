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
package de.datenente.cyberente.friends;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.network.Whereabouts;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Who can follow whom. */
class FriendControlTest {

    private static final UUID LEA = UUID.randomUUID();
    private static final Person MIA = new Person(UUID.randomUUID(), "Mia");

    private final FriendBook book = new FriendBook();
    private final Network network = mock(Network.class);
    private final Whereabouts whereabouts = mock(Whereabouts.class);
    private final Messages messages = mock(Messages.class);
    private final Player lea = mock(Player.class);
    private FriendControl control;

    @BeforeEach
    void start() {
        Friends friends = mock(Friends.class);
        when(friends.isReady()).thenReturn(true);
        when(this.network.serverName()).thenReturn("cyberente");
        when(this.lea.getUniqueId()).thenReturn(LEA);
        this.control = new FriendControl(
                friends,
                this.book,
                mock(FriendActions.class),
                mock(FriendLookup.class),
                new FriendView(this.book, this.whereabouts, mock(PlayerNames.class)),
                this.network,
                mock(TaskScheduler.class),
                this.messages);
        settings();
        this.book.replaceAll(List.of(new Relation(Pair.of(LEA, MIA.id()), RelationState.FRIENDS, LEA, 1)));
    }

    private void settings(FriendSetting... off) {
        this.book.put(List.of(new FriendPlayer(MIA.id(), MIA.name(), 1, Set.of(off))));
    }

    private void miaIsOn(String server) {
        when(this.whereabouts.serverOf(MIA.id())).thenReturn(Optional.ofNullable(server));
    }

    private void refuses(String key) {
        this.control.jump(this.lea, "mia");
        verify(this.messages).send(this.lea, key, "Mia");
        verify(this.network, never()).switchTo(any(), anyString());
    }

    @Test
    void followsToTheOtherServer() {
        miaIsOn("space");
        this.control.jump(this.lea, "mia");
        verify(this.network).switchTo(this.lea, "space");
    }

    @Test
    void staysOnTheSameServer() {
        miaIsOn("cyberente");
        refuses("friend.jump.here");
    }

    @Test
    void asksTheSetting() {
        miaIsOn("space");
        settings(FriendSetting.JUMP);
        refuses("friend.jump.not-allowed");
    }

    /** Hidden players have no server for the others. */
    @Test
    void doesNotTellThatSomebodyHiddenForbidsIt() {
        miaIsOn(null);
        settings(FriendSetting.JUMP);
        refuses("friend.jump.offline");
    }

    @Test
    void aHiddenStatusLooksLikeOffline() {
        miaIsOn("space");
        settings(FriendSetting.ONLINE);
        refuses("friend.jump.offline");
    }

    @Test
    void onlyFriendsCanFollow() {
        miaIsOn("space");
        this.book.replaceAll(List.of());
        this.control.jump(this.lea, "Mia");
        verify(this.messages).send(this.lea, "friend.answer.not-friends", "Mia");
        verify(this.network, never()).switchTo(any(), anyString());
    }
}
