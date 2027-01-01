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

import de.datenente.cyberente.modes.PlayMode;
import java.io.IOException;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/** The ender chest of a player. Its group is the name of the chest, see {@link EnderChests}; level and XP are not used. */
final class EnderChestCarrier implements Carrier {

    private final Player player;
    private final NamespacedKey modeKey;

    /** @param modeKey key of the mode in the player's PersistentDataContainer */
    EnderChestCarrier(Player player, NamespacedKey modeKey) {
        this.player = player;
        this.modeKey = modeKey;
    }

    /** Never null: without a mark it is the one from before there were modes, that of the main mode. */
    @Override
    public String group() {
        PersistentDataContainer data = this.player.getPersistentDataContainer();
        return EnderChests.name(PlayMode.ofStored(data.get(this.modeKey, PersistentDataType.STRING)));
    }

    @Override
    public void setGroup(String group) {
        this.player
                .getPersistentDataContainer()
                .set(
                        this.modeKey,
                        PersistentDataType.STRING,
                        EnderChests.mode(group).id());
    }

    @Override
    public GroupItems read() throws IOException {
        // Nobody may go on in the chest of the other mode; also brings the item on the cursor to the inventory
        this.player.closeInventory();
        return new GroupItems(ItemCodec.encode(this.player.getEnderChest().getContents()), 0, 0f);
    }

    @Override
    public Replacement prepare(@Nullable GroupItems items) throws IOException {
        Inventory chest = this.player.getEnderChest();
        ItemStack[] contents = items == null ? new ItemStack[0] : ItemCodec.decode(items.contents());
        if (contents.length > chest.getSize()) {
            throw new IOException(contents.length + " slots do not fit into " + chest.getSize());
        }
        return new Replacement() {
            private ItemStack[] old = {};

            @Override
            public void run() {
                this.old = chest.getContents();
                try {
                    chest.setContents(contents);
                } catch (RuntimeException ex) {
                    undo();
                    throw ex;
                }
            }

            @Override
            public void undo() {
                chest.setContents(this.old);
            }
        };
    }

    @Override
    public void saveFile() {
        this.player.saveData();
    }
}
