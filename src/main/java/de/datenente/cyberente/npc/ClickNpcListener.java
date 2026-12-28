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

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.function.BiConsumer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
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

/**
 * Clicks on NPCs, and keeps them where and how they are. Also needed while what they do is switched off.
 */
public final class ClickNpcListener implements Listener {

    private final NpcGroup npcs;
    private final BiConsumer<Player, String> onClick;

    /** @param onClick gets the player and the job of the NPC, on the player's thread */
    public ClickNpcListener(ClickNpcs npcs, BiConsumer<Player, String> onClick) {
        this((NpcGroup) npcs, onClick);
    }

    ClickNpcListener(NpcGroup npcs, BiConsumer<Player, String> onClick) {
        this.npcs = npcs;
        this.onClick = onClick;
    }

    // region Clicks
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEntityEvent event) {
        String job = this.npcs.jobOf(event.getRightClicked());
        if (job == null) return;
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) this.onClick.accept(event.getPlayer(), job);
    }

    /** The same click again, with the position. */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteractAt(PlayerInteractAtEntityEvent event) {
        protect(event.getRightClicked(), event);
    }

    /** Tapping on a phone is an attack. */
    @EventHandler(priority = EventPriority.LOW)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        String job = this.npcs.jobOf(event.getAttacked());
        if (job == null) return;
        event.setCancelled(true);
        this.onClick.accept(event.getPlayer(), job);
    }
    // endregion

    // region Protection
    /** Placed or loaded with its chunk. */
    @EventHandler
    public void onAdd(EntityAddToWorldEvent event) {
        String job = this.npcs.jobOf(event.getEntity());
        if (job != null) this.npcs.live((Mannequin) event.getEntity(), job);
    }

    /** {@code /kill} still works, to get rid of an NPC while its plugin part is off. */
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
        if (this.npcs.jobOf(entity) != null) event.setCancelled(true);
    }
    // endregion
}
