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
package de.datenente.cyberente.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.messages.Messages;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcClicksTest {

    private static final Logger LOGGER = Logger.getLogger(NpcClicksTest.class.getName());

    @TempDir
    Path folder;

    private final FakeKind shop = new FakeKind("shop");
    private final PlacedNpcs npcs = mock(PlacedNpcs.class);
    private final Messages messages = mock(Messages.class);
    private long now;
    private NpcClicks clicks;

    @BeforeEach
    void setUp() {
        NpcsFile file = new NpcsFile(LOGGER, this.folder, Runnable::run);
        file.add("a", "shop", "x", new NpcPlace("world", 0, 0, 0, 0));
        file.add("b", "gone", "", new NpcPlace("world", 0, 0, 0, 0));
        NpcKinds kinds = new NpcKinds();
        kinds.add(this.shop);
        this.clicks = new NpcClicks(file, kinds, this.npcs, this.messages, () -> this.now);
    }

    private static Player player(boolean admin) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.hasPermission(Npcs.PERMISSION)).thenReturn(admin);
        return player;
    }

    private void pass(Duration time) {
        this.now += time.toNanos();
    }

    @Test
    void eachPlayerWaitsBetweenClicks() {
        Player anna = player(false);
        this.clicks.click(anna, "a");
        this.clicks.click(anna, "a");
        this.clicks.click(player(false), "a");
        assertEquals(List.of("x", "x"), this.shop.clicks);
        pass(NpcClicks.COOLDOWN);
        this.clicks.click(anna, "a");
        assertEquals(3, this.shop.clicks.size());
    }

    @Test
    void anNpcWithoutItsPluginSaysSo() {
        Player anna = player(false);
        this.clicks.click(anna, "b");
        verify(this.messages).send(anna, "npc.unknown.click");
    }

    @Test
    void removesOnlyTheNextOne() {
        Player admin = player(true);
        this.clicks.removeNext(admin);
        this.clicks.click(player(true), "a");
        verify(this.npcs, never()).remove(anyString());
        this.clicks.click(admin, "a");
        verify(this.npcs).remove("a");
        pass(NpcClicks.COOLDOWN);
        this.clicks.click(admin, "a");
        assertEquals(2, this.shop.clicks.size(), "the other player and the second click");
    }

    @Test
    void theRemovalEnds() {
        Player admin = player(true);
        this.clicks.removeNext(admin);
        pass(NpcClicks.REMOVE_TIME.plusMillis(1));
        this.clicks.click(admin, "a");
        verify(this.npcs, never()).remove(anyString());
        assertEquals(1, this.shop.clicks.size());
    }

    @Test
    void whoIsNoAdminAnyMoreRemovesNothing() {
        Player player = player(false);
        this.clicks.removeNext(player);
        this.clicks.click(player, "a");
        verify(this.npcs, never()).remove(anyString());
    }
}
