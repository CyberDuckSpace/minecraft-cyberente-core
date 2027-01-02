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
package de.datenente.cyberente.adminmodes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.gson.JsonParser;
import de.datenente.cyberente.menu.ModWindows;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AdminModesTest {

    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final Plugin plugin = mock(Plugin.class);
    private final Player player = mock(Player.class);
    private final AdminModes modes = new AdminModes(
            this.plugin, this.scheduler, Messages.bundled(Logger.getLogger(AdminModesTest.class.getName())));
    private final ModeSign vanish =
            this.modes.add(this.plugin, new AdminMode(Component.text("Unsichtbar"), ModeColor.ADMIN));
    private final ModeSign build =
            this.modes.add(this.plugin, new AdminMode(Component.text("Bauen"), ModeColor.BUILDING));

    @BeforeEach
    void runsTasksAtOnce() {
        when(this.scheduler.runOn(any(), any(), any())).thenAnswer(call -> {
            call.<Runnable>getArgument(1).run();
            return null;
        });
        when(this.plugin.isEnabled()).thenReturn(true);
        when(this.player.getUniqueId()).thenReturn(new UUID(7, 1));
        when(this.player.getListeningPluginChannels()).thenReturn(Set.of());
    }

    private BossBar bar() {
        ArgumentCaptor<BossBar> bar = ArgumentCaptor.forClass(BossBar.class);
        verify(this.player).showBossBar(bar.capture());
        return bar.getValue();
    }

    private static String name(BossBar bar) {
        return PlainTextComponentSerializer.plainText().serialize(bar.name());
    }

    @Test
    void allModesShareOneBar() {
        this.build.show(this.player, true);
        BossBar bar = bar();
        assertEquals("Bauen", name(bar));
        assertEquals(BossBar.Color.YELLOW, bar.color());

        this.vanish.show(this.player, true);
        this.vanish.show(this.player, true);
        assertEquals("Unsichtbar \u00B7 Bauen", name(bar()));
        assertEquals(BossBar.Color.RED, bar.color());

        this.vanish.show(this.player, false);
        assertEquals("Bauen", name(bar));
        verify(this.player, never()).hideBossBar(any());
        this.build.show(this.player, false);
        verify(this.player).hideBossBar(bar);
    }

    @Test
    void nothingHappensWithoutAMode() {
        this.build.show(this.player, false);
        this.modes.onQuit(new PlayerQuitEvent(this.player, (Component) null, PlayerQuitEvent.QuitReason.DISCONNECTED));
        verify(this.player, never()).showBossBar(any());
        verify(this.player, never()).hideBossBar(any());
    }

    @Test
    void theBarGoesWithThePlayer() {
        this.vanish.show(this.player, true);
        BossBar bar = bar();
        this.modes.onQuit(new PlayerQuitEvent(this.player, (Component) null, PlayerQuitEvent.QuitReason.DISCONNECTED));
        verify(this.player).hideBossBar(bar);

        // Only the other one after he is back
        this.build.show(this.player, true);
        ArgumentCaptor<BossBar> bars = ArgumentCaptor.forClass(BossBar.class);
        verify(this.player, times(2)).showBossBar(bars.capture());
        assertEquals("Bauen", name(bars.getValue()));
    }

    @Test
    void aStoppedPluginHasNoModes() {
        when(this.plugin.isEnabled()).thenReturn(false);
        this.vanish.show(this.player, true);
        verify(this.player, never()).showBossBar(any());
    }

    private void saysToTheMod(String json) {
        ArgumentCaptor<byte[]> message = ArgumentCaptor.forClass(byte[].class);
        verify(this.player).sendPluginMessage(eq(this.plugin), eq(ModWindows.CHANNEL), message.capture());
        assertEquals(
                JsonParser.parseString(json),
                JsonParser.parseString(new String(message.getValue(), StandardCharsets.UTF_8)));
        clearInvocations(this.player);
    }

    /** The mod has the same example in its tests. */
    @Test
    void theModGetsTheColour() throws IOException {
        this.build.show(this.player, true);
        verify(this.player, never()).sendPluginMessage(any(), any(), any());

        when(this.player.getListeningPluginChannels()).thenReturn(Set.of(ModWindows.CHANNEL));
        this.modes.onChannel(new PlayerRegisterChannelEvent(this.player, ModWindows.CHANNEL));
        saysToTheMod(Files.readString(Path.of("src/test/resources/mod-menu/mode.json")));

        this.build.show(this.player, false);
        saysToTheMod("{\"type\": \"mode\", \"menu\": 0}");
        this.modes.onChannel(new PlayerRegisterChannelEvent(this.player, ModWindows.CHANNEL));
        verify(this.player, never()).sendPluginMessage(any(), any(), any());
    }
}
