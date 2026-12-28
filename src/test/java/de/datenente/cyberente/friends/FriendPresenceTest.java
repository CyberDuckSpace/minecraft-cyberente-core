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
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FriendPresenceTest {

    private static final UUID LEA = UUID.randomUUID();

    private final FriendActions actions = mock(FriendActions.class);
    private final Player player = mock(Player.class);
    /** What runs once the time for a switch is over. */
    private final List<Runnable> later = new ArrayList<>();

    private boolean hidden;
    private FriendPresence presence;

    @BeforeEach
    void start() {
        TaskScheduler scheduler = mock(TaskScheduler.class);
        when(scheduler.runAsyncLater(any(), any())).thenAnswer(call -> {
            this.later.add(call.getArgument(0));
            return null;
        });
        when(this.actions.arrived(any(), anyBoolean())).thenReturn(CompletableFuture.completedFuture(0L));
        when(this.player.getUniqueId()).thenReturn(LEA);
        when(this.player.getName()).thenReturn("Lea");
        this.presence = new FriendPresence(this.actions, mock(FriendDisplay.class), player -> this.hidden, scheduler);
    }

    private void join() {
        this.presence.onJoin(new PlayerJoinEvent(this.player, Component.empty()));
    }

    private void quit() {
        this.presence.onQuit(
                new PlayerQuitEvent(this.player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
    }

    private void timePasses() {
        this.later.forEach(Runnable::run);
        this.later.clear();
    }

    @Test
    void whoStaysAwayIsOffline() {
        join();
        quit();
        verify(this.actions, never()).stayedAway(any());
        timePasses();
        verify(this.actions).stayedAway(LEA);
    }

    @Test
    void whoComesBackSoonWasNeverGone() {
        quit();
        join();
        timePasses();
        verify(this.actions, never()).stayedAway(any());
        // The time starts again with every leave
        quit();
        join();
        quit();
        timePasses();
        verify(this.actions, times(1)).stayedAway(LEA);
    }

    @Test
    void whoLeavesHiddenLeavesSilently() {
        this.hidden = true;
        join();
        verify(this.actions).arrived(any(), eq(false));
        quit();
        verify(this.actions).leaves(LEA, false);
        timePasses();
        verify(this.actions, never()).stayedAway(any());
    }

    @Test
    void whoComesBackHiddenCountsAsGone() {
        quit();
        this.hidden = true;
        join();
        timePasses();
        verify(this.actions).stayedAway(LEA);
    }
}
