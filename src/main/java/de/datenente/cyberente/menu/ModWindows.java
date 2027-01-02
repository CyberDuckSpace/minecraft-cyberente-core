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

import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * The menus that are open in our Java mod ({@link ModStyle}). The server remembers the last menu of each player and
 * believes the mod nothing: an answer only names a menu, a button and what was filled in. It counts once, for the menu
 * the player has open, in the same world, while he is alive and for the time a click in the chat works.
 *
 * <p>There is one of it, which Core starts. {@link Menus} of all plugins find it as service of Bukkit.
 */
public final class ModWindows implements Listener, PluginMessageListener {

    /** Ends the names of the channels: a mod with another version does not listen to them. */
    private static final String VERSION = "/1";

    /** From the server to the mod; also for other messages than those about menus. */
    public static final String CHANNEL = "cyberente:menu" + VERSION;

    /** From the mod to the server. */
    static final String ANSWERS = "cyberente:menu_answer" + VERSION;

    /** A menu that does not fit is a dialog; the network takes twice as much. */
    static final int MAX_BYTES = 512 * 1024;

    /** @param fallback shows it as dialog */
    private record Open(int number, ModMenu menu, UUID world, Instant until, boolean used, Consumer<Player> fallback) {

        Open afterClick() {
            return new Open(this.number, this.menu, this.world, this.until, true, this.fallback);
        }
    }

    private final Plugin plugin;
    private final TaskScheduler scheduler;
    private final Clock clock;
    private final ModMessages messages;
    private final AtomicInteger numbers = new AtomicInteger();

    /** The last menu of each player. Changed on his thread, looked at from the network, too. */
    private final Map<UUID, Open> open = new ConcurrentHashMap<>();

    public ModWindows(Plugin plugin, TaskScheduler scheduler) {
        this(
                plugin,
                scheduler,
                Clock.systemUTC(),
                new ModMessages(icon -> icon.item().serializeAsBytes()));
    }

    ModWindows(Plugin plugin, TaskScheduler scheduler, Clock clock, ModMessages messages) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.clock = clock;
        this.messages = messages;
    }

    /** Once, by Core. */
    public void start() {
        var server = this.plugin.getServer();
        server.getMessenger().registerOutgoingPluginChannel(this.plugin, CHANNEL);
        server.getMessenger().registerIncomingPluginChannel(this.plugin, ANSWERS, this);
        server.getPluginManager().registerEvents(this, this.plugin);
        server.getServicesManager().register(ModWindows.class, this, this.plugin, ServicePriority.Normal);
    }

    /** Empty while Core is not running. */
    static Optional<ModWindows> find() {
        return Optional.ofNullable(Bukkit.getServicesManager().load(ModWindows.class));
    }

    /**
     * On the player's thread.
     *
     * @param fallback shows the menu as dialog if the mod cannot show it after all
     * @return false if it is too big, or what the player can fill in
     */
    boolean show(Player player, ModMenu menu, Consumer<Player> fallback) {
        if (!menu.isAnswerable()) return false;
        int number = this.numbers.incrementAndGet();
        byte[] message = this.messages.open(number, menu);
        if (message.length > MAX_BYTES) return false;
        Instant until = this.clock.instant().plus(Menus.CALLBACK_LIFETIME);
        this.open.put(
                player.getUniqueId(), new Open(number, menu, player.getWorld().getUID(), until, false, fallback));
        player.sendPluginMessage(this.plugin, CHANNEL, message);
        return true;
    }

    /** Closes the window if there is one. On the player's thread. */
    void close(Player player) {
        Open menu = this.open.remove(player.getUniqueId());
        // The mod leaves alone what came after this menu
        if (menu != null) player.sendPluginMessage(this.plugin, CHANNEL, this.messages.close(menu.number()));
    }

    // region Answers
    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        // Nobody without a menu makes work
        if (!channel.equals(ANSWERS) || !this.open.containsKey(player.getUniqueId())) return;
        ModAnswer.read(message).ifPresent(answer -> this.scheduler.runOn(player, () -> answered(player, answer), null));
    }

    private void answered(Player player, ModAnswer answer) {
        Open menu = this.open.get(player.getUniqueId());
        if (menu == null || menu.number() != answer.menu()) return;
        switch (answer.kind()) {
            case CLOSED -> this.open.remove(player.getUniqueId());
            case FAILED -> {
                this.open.remove(player.getUniqueId());
                if (!menu.used()) menu.fallback().accept(player);
            }
            case CLICK -> clicked(player, menu, answer);
        }
    }

    private void clicked(Player player, Open open, ModAnswer answer) {
        if (open.used()) return;
        if (isOver(player, open)) {
            close(player);
            return;
        }
        ModMenu menu = open.menu();
        menu.button(answer.button())
                .ifPresent(button -> menu.answers(button, answer).ifPresent(answers -> {
                    this.open.put(player.getUniqueId(), open.afterClick());
                    try {
                        button.click(player, answers);
                    } finally {
                        // Without the next menu there is nothing more to click
                        if (menu.closesAfter(button)) closeIfLast(player, open.number());
                    }
                }));
    }

    private boolean isOver(Player player, Open open) {
        return player.isDead()
                || !player.getWorld().getUID().equals(open.world())
                || this.clock.instant().isAfter(open.until());
    }

    private void closeIfLast(Player player, int number) {
        Open last = this.open.get(player.getUniqueId());
        if (last != null && last.number() == number) close(player);
    }
    // endregion

    // region Players
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.open.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        close(event.getEntity());
    }

    /** Folia has no such event; there the next click closes it. */
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        close(event.getPlayer());
    }
    // endregion
}
