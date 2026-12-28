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
package de.datenente.cyberente.servertest;

import static de.datenente.cyberente.servertest.ServerTestPlugin.isTrue;

import java.lang.reflect.Proxy;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** A player with an inventory. */
final class ItemHolder {

    static final int SLOTS = 9;

    final FakePlayer fake;
    final Inventory items = Bukkit.createInventory(null, SLOTS);
    volatile boolean online = true;
    volatile int saved;

    ItemHolder(CoreServerTest test) {
        this.fake = new FakePlayer(test);
        PlayerInventory inventory = (PlayerInventory) Proxy.newProxyInstance(
                ItemHolder.class.getClassLoader(),
                new Class<?>[] {PlayerInventory.class},
                (proxy, method, args) -> method.getName().equals("getItemInMainHand")
                        ? this.items.getItem(0)
                        : Inventory.class
                                .getMethod(method.getName(), method.getParameterTypes())
                                .invoke(this.items, args));
        this.fake.answer("getInventory", args -> inventory);
        this.fake.answer("isConnected", args -> this.online);
        this.fake.answer("isDead", args -> false);
        this.fake.answer("isSneaking", args -> false);
        this.fake.answer("getItemOnCursor", args -> ItemStack.empty());
        this.fake.answer("saveData", args -> ++this.saved);
    }

    Player player() {
        return this.fake.player();
    }

    UUID id() {
        return player().getUniqueId();
    }

    ItemStack first() {
        ItemStack item = this.items.getItem(0);
        isTrue(item != null, "no item, but: " + this.fake.lastMessage());
        return item;
    }
}
