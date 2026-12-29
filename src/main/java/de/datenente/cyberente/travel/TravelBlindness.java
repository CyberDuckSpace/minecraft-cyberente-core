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
package de.datenente.cyberente.travel;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.settings.PlayerSetting;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Makes players blind for a moment when they come into another world, no matter how, and when they travel far in the same
 * one, by a command of any plugin or with a ship. The effect ends on its own, also for somebody who leaves meanwhile. Folia
 * has no event for such teleports: nothing happens there.
 */
public final class TravelBlindness implements Listener {

    /** The client lets it fade out in the last second. */
    private static final int DURATION_TICKS = 30;

    /** A shorter way is no travel, e.g. getting out of a vehicle. */
    static final double MIN_DISTANCE = 32;

    private static final NamespacedKey OFF = new NamespacedKey("cyberente", "travel_blindness_off");

    private final Messages messages;

    public TravelBlindness(Messages messages) {
        this.messages = messages;
    }

    /** The entry of {@code /settings}. */
    public PlayerSetting setting() {
        return new PlayerSetting(
                this.messages.text("travel.blindness"),
                Material.INK_SAC,
                player -> this.messages.text(isOn(player) ? "common.on" : "common.off"),
                player -> true,
                (player, reopen) -> {
                    toggle(player);
                    reopen.run();
                });
    }

    private static boolean isOn(Player player) {
        return !player.getPersistentDataContainer().has(OFF);
    }

    private static void toggle(Player player) {
        PersistentDataContainer data = player.getPersistentDataContainer();
        if (isOn(player)) data.set(OFF, PersistentDataType.BOOLEAN, true);
        else data.remove(OFF);
    }

    /** Also through portals and after death. */
    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        blind(event.getPlayer());
    }

    /** The chunks are loaded by now, so it starts right with the change. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (isFarTravel(event.getCause(), event.getFrom(), event.getTo())) blind(event.getPlayer());
    }

    /** A longer blindness stays. */
    private static void blind(Player player) {
        if (!isOn(player)) return;
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, DURATION_TICKS, 0, false, false, false));
    }

    /** Within one world; another one has its own event. */
    static boolean isFarTravel(TeleportCause cause, Location from, Location to) {
        if (cause != TeleportCause.PLUGIN && cause != TeleportCause.COMMAND) return false;
        return from.getWorld().equals(to.getWorld()) && from.distanceSquared(to) >= MIN_DISTANCE * MIN_DISTANCE;
    }
}
