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
package de.datenente.cyberente.items;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Predicate;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Tells the Java mod the {@link ExtraItems}, for its tab in the creative inventory. */
public final class ItemListSender implements Listener {

    /** Only the mod listens to it. */
    static final String CHANNEL = "cyberente:items";

    private final Plugin plugin;
    private final ExtraItems items;
    private final Predicate<Player> hasPack;

    /** @param hasPack whether a player has the resource pack; knows it before this listener does */
    public ItemListSender(Plugin plugin, ExtraItems items, Predicate<Player> hasPack) {
        this.plugin = plugin;
        this.items = items;
        this.hasPack = hasPack;
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
    }

    /** The mod registers its channels before the join or shortly after. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        sendIfListening(event.getPlayer());
    }

    private void sendIfListening(Player player) {
        if (player.getListeningPluginChannels().contains(CHANNEL)) send(player);
    }

    /** The items look different now. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onResourcePackStatus(PlayerResourcePackStatusEvent event) {
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED, DISCARDED -> sendIfListening(event.getPlayer());
            default -> {
                // Still loading, or it stays without the pack
            }
        }
    }

    @EventHandler
    public void onChannel(PlayerRegisterChannelEvent event) {
        if (event.getChannel().equals(CHANNEL)) send(event.getPlayer());
    }

    private void send(Player player) {
        if (!player.hasPermission(ExtraItems.PERMISSION)) return;
        List<ItemStack> all = this.hasPack.test(player) ? this.items.allWithPack() : this.items.all();
        List<byte[]> list = all.stream().map(ItemStack::serializeAsBytes).toList();
        player.sendPluginMessage(this.plugin, CHANNEL, message(list));
    }

    /** The number of items, then the length and the bytes of each. */
    static byte[] message(List<byte[]> items) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(items.size());
            for (byte[] item : items) {
                out.writeInt(item.length);
                out.write(item);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return bytes.toByteArray();
    }
}
