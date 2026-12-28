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
package de.datenente.cyberente.money;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import java.util.Arrays;
import org.bukkit.block.Block;
import org.bukkit.block.Crafter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/** A right click pays an item with money in; nothing else can use it up. */
final class CoinListener implements Listener {

    private final CoinDesk desk;
    private final Messages messages;

    CoinListener(CoinDesk desk, Messages messages) {
        this.desk = desk;
        this.messages = messages;
    }

    /**
     * Not {@code ignoreCancelled}: clicks into the air arrive as cancelled. Bedrock sends no right click into the air for
     * a nugget, only the swing of the arm.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (!CoinStack.isCoin(item) || event.useItemInHand() == Event.Result.DENY) return;
        Player player = event.getPlayer();
        if (!paysIn(event, player)) return;
        event.setUseItemInHand(Event.Result.DENY);
        // One click counts for both hands
        boolean isSecond = event.getHand() == EquipmentSlot.OFF_HAND
                && CoinStack.isCoin(player.getInventory().getItemInMainHand());
        if (isSecond) return;
        CoinStack.number(item)
                .ifPresentOrElse(
                        number -> this.desk.redeem(player, number),
                        () -> this.messages.send(player, "money.coin.unknown"));
    }

    private static boolean paysIn(PlayerInteractEvent event, Player player) {
        return switch (event.getAction()) {
            case RIGHT_CLICK_AIR -> true;
            // A chest opens, so that the item can go into it
            case RIGHT_CLICK_BLOCK -> player.isSneaking() || !opens(event.getClickedBlock());
            case LEFT_CLICK_AIR -> BedrockPlayers.hasBedrockClient(player);
            case LEFT_CLICK_BLOCK, PHYSICAL -> false;
        };
    }

    private static boolean opens(@Nullable Block block) {
        return block != null && block.getType().isInteractable();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        this.desk.returnLost(event.getPlayer());
    }

    // region Not an ingredient
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraft(PrepareItemCraftEvent event) {
        if (hasCoin(event.getInventory().getMatrix())) event.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        if (event.getBlock().getState(false) instanceof Crafter crafter
                && hasCoin(crafter.getInventory().getContents())) {
            event.setCancelled(true);
        }
    }

    /** A new name could promise more than there is. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvil(PrepareAnvilEvent event) {
        if (hasCoin(event.getInventory().getContents())) event.setResult(null);
    }

    /** Piglins keep nuggets. */
    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)
                && CoinStack.isCoin(event.getItem().getItemStack())) event.setCancelled(true);
    }

    private static boolean hasCoin(@Nullable ItemStack[] items) {
        return Arrays.stream(items).anyMatch(CoinStack::isCoin);
    }
    // endregion
}
