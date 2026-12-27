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
package de.datenente.cyberente.inventories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.papermc.paper.event.player.PlayerPickBlockEvent;
import java.io.IOException;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class PlayerCarrierTest {

    final Player player = mock(Player.class);
    final PlayerInventory inventory = mock(PlayerInventory.class);
    static final NamespacedKey GROUP = new NamespacedKey("cyberente", "inventory_group");
    static final NamespacedKey KEPT = new NamespacedKey("cyberente", "kept_inventory_group");

    final PlayerCarrier carrier = new PlayerCarrier(this.player, GROUP, KEPT);

    @BeforeEach
    void setUp() {
        when(this.player.getInventory()).thenReturn(this.inventory);
    }

    @Test
    void preparingChangesNothing() throws IOException {
        this.carrier.prepare(null);
        // Neither valid Base64 nor an NBT API in the test
        assertThrows(IOException.class, () -> this.carrier.prepare(new GroupItems("%%%", 0, 0f)));
        assertThrows(IOException.class, () -> this.carrier.prepare(new GroupItems("aXRlbXM=", 0, 0f)));
        verify(this.inventory, never()).setContents(any());
    }

    @Test
    void failedReplaceBringsTheOldItemsBack() throws IOException {
        ItemStack[] old = {mock(ItemStack.class)};
        when(this.inventory.getContents()).thenReturn(old);
        when(this.player.getLevel()).thenReturn(7);
        doThrow(new IllegalArgumentException("level")).when(this.player).setLevel(0);

        assertThrows(IllegalArgumentException.class, this.carrier.prepare(null)::run);
        InOrder order = inOrder(this.inventory, this.player);
        order.verify(this.inventory).setContents(new ItemStack[0]);
        order.verify(this.inventory).setContents(old);
        order.verify(this.player).setLevel(7);
    }

    /** 3.10.4 could not save the items and marked where they belong. */
    @Test
    void theMarkOfKeptItemsCountsUntilTheNextSwitch() {
        PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(this.player.getPersistentDataContainer()).thenReturn(data);
        when(data.get(KEPT, PersistentDataType.STRING)).thenReturn("default");
        assertEquals("default", this.carrier.group());

        this.carrier.setGroup("space");
        verify(data).set(GROUP, PersistentDataType.STRING, "space");
        verify(data).remove(KEPT);

        when(data.get(GROUP, PersistentDataType.STRING)).thenReturn("space");
        assertEquals("space", this.carrier.group());
    }

    @Test
    void lockedItemsStayWithThePlayer() {
        GroupInventories inventories = mock(GroupInventories.class);
        LockedItemsListener listener = new LockedItemsListener(inventories);
        PlayerDropItemEvent drop = mock(PlayerDropItemEvent.class);
        when(drop.getPlayer()).thenReturn(this.player);
        Item item = mock(Item.class);
        when(item.getItemStack()).thenReturn(mock(ItemStack.class));
        when(drop.getItemDrop()).thenReturn(item);
        when(this.inventory.getStorageContents()).thenReturn(new ItemStack[1]);
        PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(this.player);

        listener.onDrop(drop);
        listener.onDeath(death);
        verify(drop, never()).setCancelled(true);
        verify(death, never()).setKeepInventory(true);

        when(inventories.isLocked(this.player)).thenReturn(true);
        listener.onDrop(drop);
        listener.onDeath(death);
        verify(drop).setCancelled(true);
        verify(death).setKeepInventory(true);
    }

    /** The server deletes the item of a cancelled drop if it does not fit back into the inventory. */
    @Test
    void lockedItemsWithoutRoomMayDrop() {
        ItemStack dropped = stack(10, 64);
        ItemStack other = stack(64, 64);
        ItemStack similar = stack(54, 64);
        when(similar.isSimilar(dropped)).thenReturn(true);
        ItemStack almostFull = stack(55, 64);
        when(almostFull.isSimilar(dropped)).thenReturn(true);

        assertTrue(LockedItemsListener.hasRoom(new ItemStack[] {other, null}, dropped));
        assertTrue(LockedItemsListener.hasRoom(new ItemStack[] {other, similar}, dropped));
        assertTrue(LockedItemsListener.hasRoom(new ItemStack[] {almostFull, almostFull}, dropped));
        assertFalse(LockedItemsListener.hasRoom(new ItemStack[] {other, almostFull}, dropped));
    }

    private static ItemStack stack(int amount, int max) {
        ItemStack stack = mock(ItemStack.class);
        when(stack.getAmount()).thenReturn(amount);
        when(stack.getMaxStackSize()).thenReturn(max);
        return stack;
    }

    /** Creative pick-block fires no inventory event. */
    @Test
    void lockedPlayersCannotPickBlocks() {
        GroupInventories inventories = mock(GroupInventories.class);
        LockedItemsListener listener = new LockedItemsListener(inventories);
        PlayerPickBlockEvent pick = mock(PlayerPickBlockEvent.class);
        when(pick.getPlayer()).thenReturn(this.player);

        listener.onPickBlock(pick);
        verify(pick, never()).setCancelled(true);
        when(inventories.isLocked(this.player)).thenReturn(true);
        listener.onPickBlock(pick);
        verify(pick).setCancelled(true);
    }
}
