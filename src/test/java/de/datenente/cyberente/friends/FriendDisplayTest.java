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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.network.Whereabouts;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FriendDisplayTest {

    private static final Person LEA = new Person(UUID.randomUUID(), "Lea");
    private static final Person MIA = new Person(UUID.randomUUID(), "Mia");
    private static final Person TOM = new Person(UUID.randomUUID(), "Tom");
    private static final String STYLED = "*Lea*";

    private final FriendBook book = new FriendBook();
    private final Map<UUID, Player> here = new HashMap<>();
    private final Set<Player> hidden = new HashSet<>();
    private final List<String> read = new ArrayList<>();
    private final Whereabouts whereabouts = mock(Whereabouts.class);
    private final BedrockPlayers bedrock = mock(BedrockPlayers.class);
    private FriendView view;
    private FriendDisplay display;

    @BeforeEach
    void start() {
        TaskScheduler scheduler = mock(TaskScheduler.class);
        when(scheduler.runGlobal(any())).thenAnswer(call -> {
            call.<Runnable>getArgument(0).run();
            return null;
        });
        PlayerNames names = mock(PlayerNames.class);
        when(names.of(any(UUID.class), any())).thenReturn(Component.text(STYLED));
        Messages messages = Messages.bundled(Logger.getLogger(FriendDisplayTest.class.getName()));
        this.view = new FriendView(this.book, this.whereabouts, names);
        this.display = new FriendDisplay(
                this.book, this.view, this.here::get, this.hidden::contains, this.bedrock, scheduler, messages);
        for (Person person : List.of(LEA, MIA, TOM)) settings(person);
        this.book.replaceAll(List.of(new Relation(Pair.of(LEA.id(), MIA.id()), RelationState.FRIENDS, LEA.id(), 1)));
        join(MIA);
        join(TOM);
    }

    private void settings(Person person, FriendSetting... off) {
        this.book.put(List.of(new FriendPlayer(person.id(), person.name(), 1, Set.of(off))));
    }

    private Player join(Person person) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(person.id());
        doAnswer(call -> this.read.add(person.name() + ": "
                        + PlainTextComponentSerializer.plainText().serialize(call.getArgument(0))))
                .when(player)
                .sendMessage(any(Component.class));
        this.here.put(person.id(), player);
        return player;
    }

    private void happens(FriendEventKind kind, Person actor, @Nullable Person target) {
        this.display.show(
                List.of(new FriendEvent(1, kind, actor.id(), target == null ? null : target.id(), Duration.ZERO)));
    }

    @Test
    void onlyFriendsHearWhoComesAndGoes() {
        happens(FriendEventKind.ONLINE, LEA, null);
        happens(FriendEventKind.OFFLINE, LEA, null);
        assertEquals(List.of("Mia: \u25CF Lea ist jetzt online.", "Mia: \u25CF Lea ist jetzt offline."), this.read);
    }

    @Test
    void settingsKeepItQuiet() {
        settings(MIA, FriendSetting.NOTIFY);
        happens(FriendEventKind.ONLINE, LEA, null);
        happens(FriendEventKind.ACCEPTED, LEA, MIA);
        happens(FriendEventKind.REQUESTED, TOM, MIA);
        settings(MIA);
        settings(LEA, FriendSetting.ONLINE);
        happens(FriendEventKind.ONLINE, LEA, null);
        happens(FriendEventKind.OFFLINE, LEA, null);
        assertTrue(this.read.isEmpty(), this.read.toString());
    }

    @Test
    void hiddenPlayersAreNotGivenAway() {
        this.hidden.add(join(LEA));
        happens(FriendEventKind.ONLINE, LEA, null);
        assertTrue(this.read.isEmpty(), this.read.toString());
        // Styled only while others see her
        assertEquals(Component.text("Lea"), this.view.name(LEA));
        when(this.whereabouts.serverOf(LEA.id())).thenReturn(Optional.of("space"));
        assertEquals(Component.text(STYLED), this.view.name(LEA));
        settings(LEA, FriendSetting.ONLINE);
        assertEquals(Component.text("Lea"), this.view.name(LEA));
        assertTrue(this.view.serverOf(LEA.id()).isEmpty());
    }

    @Test
    void aRequestCanBeAnswered() {
        happens(FriendEventKind.REQUESTED, LEA, TOM);
        assertEquals(List.of("Tom: Lea möchte mit dir befreundet sein.", "Tom: [Annehmen] [Ablehnen]"), this.read);
        this.read.clear();
        when(this.bedrock.isBedrock(any(Player.class))).thenReturn(true);
        happens(FriendEventKind.REQUESTED, LEA, TOM);
        assertEquals("Tom: Antworten mit /friend accept Lea oder /friend deny Lea", this.read.getLast());
    }

    @Test
    void theJoinShowsRequestsFromTheMeantime() {
        this.book.replaceAll(List.of(
                new Relation(Pair.of(LEA.id(), TOM.id()), RelationState.REQUESTED, LEA.id(), 10),
                new Relation(Pair.of(MIA.id(), TOM.id()), RelationState.REQUESTED, MIA.id(), 20)));
        this.display.greet(this.here.get(TOM.id()), 20);
        assertTrue(this.read.isEmpty(), this.read.toString());
        this.display.greet(this.here.get(TOM.id()), 15);
        this.display.greet(this.here.get(TOM.id()), 0);
        assertTrue(this.read.getFirst().contains("Mia") && !this.read.getFirst().contains("Lea"), this.read.toString());
        assertTrue(this.read.getLast().contains("Mia, Lea"), this.read.toString());
        this.read.clear();
        settings(TOM, FriendSetting.NOTIFY);
        this.display.greet(this.here.get(TOM.id()), 0);
        assertTrue(this.read.isEmpty(), this.read.toString());
    }
}
