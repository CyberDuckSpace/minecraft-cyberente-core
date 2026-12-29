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
package de.datenente.cyberente.whitelist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.destroystokyo.paper.event.profile.ProfileWhitelistVerifyEvent;
import com.destroystokyo.paper.profile.PlayerProfile;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.net.InetAddress;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WhitelistGateTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final UUID OPERATOR = UUID.randomUUID();

    private final Whitelist whitelist = mock();
    private final Messages messages = mock();
    private WhitelistGate gate;

    @BeforeEach
    void open() {
        when(this.messages.text(anyString())).thenAnswer(call -> Component.text((String) call.getArgument(0)));
        this.gate = new WhitelistGate(
                Logger.getLogger("test"), this.whitelist, OPERATOR::equals, this.messages, Duration.ofMillis(50));
    }

    private static AsyncPlayerPreLoginEvent login(UUID player) {
        PlayerProfile profile = mock();
        when(profile.getId()).thenReturn(player);
        when(profile.getName()).thenReturn("Anna");
        InetAddress address = InetAddress.getLoopbackAddress();
        return new AsyncPlayerPreLoginEvent("Anna", address, address, player, false, profile);
    }

    private AsyncPlayerPreLoginEvent join(UUID player, CompletableFuture<Access> answer) {
        when(this.whitelist.access(player)).thenReturn(answer);
        AsyncPlayerPreLoginEvent event = login(player);
        this.gate.onLogin(event);
        return event;
    }

    private Result result(Access access) {
        return join(PLAYER, CompletableFuture.completedFuture(access)).getLoginResult();
    }

    private static void isRefused(AsyncPlayerPreLoginEvent event, String text) {
        assertEquals(Result.KICK_WHITELIST, event.getLoginResult());
        assertEquals(Component.text(text), event.kickMessage());
    }

    @Test
    void onlyListedPlayersGetIn() {
        assertEquals(Result.ALLOWED, result(new Access(true, true, true, "Anna")));
        assertEquals(Result.KICK_WHITELIST, result(new Access(true, true, false, null)));
        assertEquals(Result.ALLOWED, result(new Access(false, false, false, null)), "the list is off");
    }

    @Test
    void theTextFitsThePlayer() {
        isRefused(
                join(PLAYER, CompletableFuture.completedFuture(new Access(true, true, false, null))),
                "whitelist.kick.not-listed");
        isRefused(
                join(PLAYER, CompletableFuture.completedFuture(new Access(true, true, false, "Anna"))),
                "whitelist.kick.removed");
    }

    @Test
    void withoutTheDatabaseNobodyGetsIn() {
        isRefused(
                join(PLAYER, CompletableFuture.failedFuture(new DatabaseUnavailableException("down"))),
                "whitelist.kick.unknown");
        isRefused(join(PLAYER, new CompletableFuture<>()), "whitelist.kick.unknown");
    }

    @Test
    void anErrorLeavesThePlayerOutside() {
        when(this.whitelist.access(PLAYER)).thenThrow(new IllegalStateException("bug"));
        AsyncPlayerPreLoginEvent event = login(PLAYER);
        assertThrows(IllegalStateException.class, () -> this.gate.onLogin(event));
        isRefused(event, "whitelist.kick.unknown");
    }

    @Test
    void operatorsGetInWithoutTheDatabase() {
        AsyncPlayerPreLoginEvent event = login(OPERATOR);
        this.gate.onLogin(event);
        assertEquals(Result.ALLOWED, event.getLoginResult());
        verifyNoInteractions(this.whitelist);
    }

    @Test
    void aBanStays() {
        AsyncPlayerPreLoginEvent event = login(OPERATOR);
        event.disallow(Result.KICK_BANNED, Component.text("banned"));
        this.gate.onLogin(event);
        assertEquals(Result.KICK_BANNED, event.getLoginResult());
        assertEquals(Component.text("banned"), event.kickMessage());
    }

    private boolean verified(Snapshot list) {
        when(this.whitelist.last()).thenReturn(list);
        ProfileWhitelistVerifyEvent event =
                new ProfileWhitelistVerifyEvent(mock(), true, false, false, Component.text("no"));
        this.gate.onVerify(event);
        return event.isWhitelisted();
    }

    @Test
    void theDatabaseCountsAndNotTheOlderListOfTheServer() {
        assertTrue(verified(new Snapshot(true, true, List.of(), Set.of())));
        assertFalse(verified(new Snapshot(false, false, List.of(), Set.of())), "nobody has switched our list yet");
        assertFalse(verified(Snapshot.EMPTY), "not read yet");
    }

    @Test
    void aNewNameIsSaved() {
        result(new Access(true, true, true, "Anna"));
        verify(this.whitelist, never()).rename(any());
        result(new Access(true, true, true, "Old"));
        verify(this.whitelist).rename(new Person(PLAYER, "Anna"));
    }
}
