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
package de.datenente.cyberente.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class ModWindowsTest {

    private static final Component TITLE = Component.text("Test");
    private static final Consumer<Player> NO_DIALOG = player -> {
        throw new AssertionError("a dialog");
    };

    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final Clock clock = mock(Clock.class);
    private final ModWindows windows =
            new ModWindows(mock(Plugin.class), this.scheduler, this.clock, new ModMessages(icon -> new byte[0]));

    private Instant now = Instant.EPOCH;
    private int clicks;

    ModWindowsTest() {
        when(this.clock.instant()).thenAnswer(call -> this.now);
        when(this.clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(this.scheduler.runOn(any(), any(), any())).thenAnswer(call -> {
            call.<Runnable>getArgument(1).run();
            return null;
        });
    }

    /** What the mod of a player gets. */
    private static final class Client {

        private final Player player = mock(Player.class);
        private final List<JsonObject> messages = new ArrayList<>();

        private Client() {
            when(this.player.getUniqueId()).thenReturn(UUID.randomUUID());
            enter(UUID.randomUUID());
            doAnswer(call -> this.messages.add(
                            JsonParser.parseString(new String(call.<byte[]>getArgument(2), StandardCharsets.UTF_8))
                                    .getAsJsonObject()))
                    .when(this.player)
                    .sendPluginMessage(any(), eq(ModWindows.CHANNEL), any());
        }

        private void enter(UUID id) {
            World world = mock(World.class);
            when(world.getUID()).thenReturn(id);
            when(this.player.getWorld()).thenReturn(world);
        }

        private int menu() {
            return this.messages.getLast().get("menu").getAsInt();
        }

        private String last() {
            return this.messages.getLast().get("type").getAsString();
        }
    }

    private MenuEntry button(Consumer<Player> onClick) {
        return MenuEntry.of(TITLE, Material.STONE, player -> {
            this.clicks++;
            onClick.accept(player);
        });
    }

    private static ModMenu menu(boolean staysOpen, MenuEntry button) {
        return new ModMenu(
                new MenuPage(
                        Menu.Kind.LIST,
                        TITLE,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(button),
                        1,
                        1,
                        null,
                        null,
                        null,
                        MenuEntry.closing(TITLE),
                        2,
                        staysOpen),
                null);
    }

    private Client open(boolean staysOpen, @Nullable Consumer<Player> onClick) {
        Client client = new Client();
        MenuEntry button = button(onClick == null ? player -> {} : onClick);
        assertTrue(this.windows.show(client.player, menu(staysOpen, button), NO_DIALOG));
        return client;
    }

    private void click(Client client, int menu, int button) {
        answer(client, "{\"type\":\"click\",\"menu\":" + menu + ",\"button\":" + button + "}");
    }

    private void answer(Client client, String answer) {
        this.windows.onPluginMessageReceived(
                ModWindows.ANSWERS, client.player, answer.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void aClickCountsOnceAndClosesTheWindow() {
        Client client = open(false, null);
        int menu = client.menu();
        click(client, menu, 0);
        assertEquals(1, this.clicks);
        assertEquals("close", client.last());
        assertEquals(menu, client.menu());
        click(client, menu, 0);
        assertEquals(1, this.clicks);
    }

    @Test
    void aWindowThatStaysCountsOnlyOneClickToo() {
        Client client = open(true, null);
        click(client, client.menu(), 0);
        click(client, client.menu(), 0);
        assertEquals(1, this.clicks);
        assertEquals("open", client.last());
    }

    @Test
    void theNextMenuReplacesTheWindow() {
        Client client = open(false, player -> this.windows.show(player, menu(false, button(next -> {})), NO_DIALOG));
        int first = client.menu();
        click(client, first, 0);
        assertEquals("open", client.last());
        click(client, first, 0);
        assertEquals(1, this.clicks, "the old menu is gone");
        click(client, client.menu(), 0);
        assertEquals(2, this.clicks);
    }

    @Test
    void onlyTheOwnMenuCanBeClicked() {
        Client client = open(false, null);
        Client other = open(false, null);
        click(other, client.menu(), 0);
        click(client, client.menu() + 100, 0);
        click(client, client.menu(), 5);
        answer(client, "nonsense");
        this.windows.onPluginMessageReceived(
                "other:channel",
                client.player,
                ("{\"type\":\"click\",\"button\":0,\"menu\":" + client.menu() + "}").getBytes(StandardCharsets.UTF_8));
        assertEquals(0, this.clicks);
        click(client, client.menu(), 0);
        assertEquals(1, this.clicks, "wrong answers do not use up the menu");
    }

    @Test
    void aClosedMenuIsGone() {
        Client client = open(false, null);
        answer(client, "{\"type\":\"closed\",\"menu\":" + client.menu() + "}");
        click(client, client.menu(), 0);
        assertEquals(0, this.clicks);
        assertEquals(1, client.messages.size(), "nothing left to close");
    }

    @Test
    void anOldMenuCloses() {
        Client client = open(false, null);
        this.now = this.now.plus(Menus.CALLBACK_LIFETIME).plus(Duration.ofSeconds(1));
        click(client, client.menu(), 0);
        assertEquals(0, this.clicks);
        assertEquals("close", client.last());
    }

    @Test
    void anotherWorldOrDeathEndsTheMenu() {
        Client traveller = open(false, null);
        traveller.enter(UUID.randomUUID());
        click(traveller, traveller.menu(), 0);
        assertEquals("close", traveller.last());

        Client dead = open(false, null);
        when(dead.player.isDead()).thenReturn(true);
        click(dead, dead.menu(), 0);
        assertEquals("close", dead.last());
        assertEquals(0, this.clicks);
    }

    @Test
    void nothingIsLeftOfAPlayerWhoLeft() {
        Client client = open(false, null);
        PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(client.player);
        this.windows.onQuit(quit);
        click(client, client.menu(), 0);
        assertEquals(0, this.clicks);
    }

    @Test
    void whatTheModCannotShowIsADialog() {
        Client client = new Client();
        List<Player> dialogs = new ArrayList<>();
        this.windows.show(client.player, menu(false, button(player -> {})), dialogs::add);
        String failed = "{\"type\":\"failed\",\"menu\":" + client.menu() + "}";
        answer(client, failed);
        answer(client, failed);
        assertEquals(List.of(client.player), dialogs);
    }

    @Test
    void aMenuThatIsTooBigIsNotSent() {
        Client client = new Client();
        MenuEntry button = button(player -> {}).withHint(Component.text("x".repeat(ModWindows.MAX_BYTES)));
        assertFalse(this.windows.show(client.player, menu(false, button), NO_DIALOG));
        assertTrue(client.messages.isEmpty());
    }

    @Test
    void theWindowClosesAlsoIfTheClickFails() {
        Client client = open(false, player -> {
            throw new IllegalStateException("broken");
        });
        try {
            click(client, client.menu(), 0);
        } catch (IllegalStateException expected) {
            assertEquals("close", client.last());
            return;
        }
        throw new AssertionError("the error is gone");
    }
}
