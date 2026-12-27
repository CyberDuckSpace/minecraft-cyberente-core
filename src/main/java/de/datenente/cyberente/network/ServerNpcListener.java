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
package de.datenente.cyberente.network;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Clicks on the {@link ServerNpcs}, and keeps them where and how they are. Also needed while the network is off. */
final class ServerNpcListener implements Listener {

    private final ServerNpcs npcs;
    private final ServerSwitch serverSwitch;

    ServerNpcListener(ServerNpcs npcs, ServerSwitch serverSwitch) {
        this.npcs = npcs;
        this.serverSwitch = serverSwitch;
    }

    // region Clicks
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEntityEvent event) {
        String server = this.npcs.serverOf(event.getRightClicked());
        if (server == null) return;
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) click(event.getPlayer(), server);
    }

    /** The same click again, with the position. */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteractAt(PlayerInteractAtEntityEvent event) {
        protect(event.getRightClicked(), event);
    }

    /** Tapping on a phone is an attack. */
    @EventHandler(priority = EventPriority.LOW)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        String server = this.npcs.serverOf(event.getAttacked());
        if (server == null) return;
        event.setCancelled(true);
        click(event.getPlayer(), server);
    }

    private void click(Player player, String server) {
        if (player.hasPermission(Network.PERMISSION)) this.serverSwitch.switchTo(player, server);
    }
    // endregion

    // region Protection
    /** Placed or loaded with its chunk. */
    @EventHandler
    public void onAdd(EntityAddToWorldEvent event) {
        if (this.npcs.serverOf(event.getEntity()) != null) this.npcs.keepInPlace(event.getEntity());
    }

    /** {@code /kill} still works, to get rid of an NPC while the network is off. */
    @EventHandler(priority = EventPriority.LOW)
    public void onDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.KILL) protect(event.getEntity(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onMount(EntityMountEvent event) {
        protect(event.getEntity(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPortal(EntityPortalEvent event) {
        protect(event.getEntity(), event);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onEffect(EntityPotionEffectEvent event) {
        protect(event.getEntity(), event);
    }

    private void protect(Entity entity, Cancellable event) {
        if (this.npcs.serverOf(entity) != null) event.setCancelled(true);
    }
    // endregion
}
