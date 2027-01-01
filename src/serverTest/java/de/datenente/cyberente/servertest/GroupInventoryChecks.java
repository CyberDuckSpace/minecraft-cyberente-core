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

import static de.datenente.cyberente.servertest.ServerTestPlugin.eventually;
import static de.datenente.cyberente.servertest.ServerTestPlugin.isTrue;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.core.CyberEnteCore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/** Own items per world group, with a player who really changes worlds, dies and comes back. */
final class GroupInventoryChecks {

    private static final String AWAY = "servertest_away";
    private static final Set<Material> USED = Set.of(
            Material.DIAMOND_SWORD,
            Material.DIAMOND,
            Material.COBBLESTONE,
            Material.IRON_HELMET,
            Material.SHIELD,
            Material.DIRT,
            Material.GOLD_INGOT);
    /** Longer than the timer that looks for missed switches. */
    private static final long LATER_MILLIS = 1500;

    private static final int NEAR = 32;

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private World home;
    private World away;
    private World alsoAway;

    GroupInventoryChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
    }

    /** Everything a world group keeps apart. */
    private record Carried(List<@Nullable ItemStack> items, int level, float exp) {

        private static Carried of(Player player) {
            List<@Nullable ItemStack> items = Arrays.stream(
                            player.getInventory().getContents())
                    .map(item -> item == null ? null : item.clone())
                    .toList();
            return new Carried(items, player.getLevel(), player.getExp());
        }

        private boolean isNothing() {
            return this.items.stream().allMatch(item -> item == null) && this.level == 0 && this.exp == 0;
        }
    }

    void run() {
        WorldsConfig worlds = this.core.getWorldsConfig();
        try {
            this.test.onServer(() -> {
                this.home = Bukkit.getWorlds().get(0);
                this.away = Bukkit.getWorlds().get(1);
                this.alsoAway = Bukkit.getWorlds().get(2);
                worlds.addWorldGroup(AWAY, this.away.getName());
                worlds.addWorldGroup(AWAY, this.alsoAway.getName());
                return true;
            });
        } catch (Exception failure) {
            this.test.check("two world groups", () -> {
                throw failure;
            });
            return;
        }
        // Without a database over the local files
        this.test.check("world groups: other items away, the same ones back home", this::swapsAndRestores);
        this.test.check("world groups: worlds of one group share the items", this::sharesInAGroup);
        this.test.check(
                "world groups: a regrouped world switches at once, also the cursor", this::followsRegroupedWorlds);
        this.test.check("world groups: a rejoin away keeps both", this::survivesARejoin);
        this.test.check("world groups: a death away costs only the items there", this::losesOnlyTheItemsThere);
        if (!CoreServerTest.DATABASE) {
            this.test.check("world groups: a silent database locks the items", this::locksWhileTheDatabaseIsSilent);
        }
        worlds.removeWorldGroup(AWAY);
    }

    // region Checks
    private void swapsAndRestores() throws Exception {
        try (TestPlayer player = joined("GroupSwap")) {
            Carried packed = pack(player);
            go(player, this.away);
            isTrue(carried(player).isNothing(), "took along: " + carried(player));
            // The same in all groups of a mode
            isTrue(
                    player.act(() -> player.player().getEnderChest().contains(Material.EMERALD)),
                    "the ender chest is another one");
            give(player, ItemStack.of(Material.DIRT, 7));
            Carried there = carried(player);
            for (int round = 0; round < 3; round++) {
                go(player, this.home);
                isTrue(carried(player).equals(packed), "home again with " + carried(player));
                go(player, this.away);
                isTrue(carried(player).equals(there), "away again with " + carried(player));
            }
            // Whatever comes later must not switch again
            TimeUnit.MILLISECONDS.sleep(LATER_MILLIS);
            isTrue(carried(player).equals(there), "changed later: " + carried(player));
            isTrue(onGround(this.home) + onGround(this.away) == 0, "items on the ground");
        }
    }

    private void sharesInAGroup() throws Exception {
        try (TestPlayer player = joined("GroupShare")) {
            go(player, this.away);
            Carried packed = pack(player);
            go(player, this.alsoAway);
            isTrue(carried(player).equals(packed), "lost in the same group: " + carried(player));
        }
    }

    /** Without a change of the world nothing else puts the cursor away. */
    private void followsRegroupedWorlds() throws Exception {
        try (TestPlayer player = joined("GroupRegroup")) {
            go(player, this.alsoAway);
            Carried packed = pack(player);
            ItemStack held = ItemStack.of(Material.GOLD_INGOT, 12);
            WorldsConfig worlds = this.core.getWorldsConfig();
            player.act(() -> {
                player.player().setItemOnCursor(held.clone());
                worlds.removeWorldGroup(AWAY, this.alsoAway.getName());
                return true;
            });
            try {
                carriesGroup(player, "default");
                isTrue(carried(player).isNothing(), "kept: " + carried(player));
                isTrue(player.act(() -> player.count(held)) == 0, "kept what was on the cursor");
            } finally {
                this.test.onServer(() -> {
                    worlds.addWorldGroup(AWAY, this.alsoAway.getName());
                    return true;
                });
            }
            carriesGroup(player, AWAY);
            int back = player.act(() -> player.count(held));
            isTrue(back == held.getAmount() && onGround(this.alsoAway) == 0, back + " from the cursor came back");
            player.act(() -> {
                player.player().getInventory().remove(Material.GOLD_INGOT);
                return true;
            });
            isTrue(carried(player).equals(packed), "came back with " + carried(player));
        }
    }

    private void survivesARejoin() throws Exception {
        try (TestPlayer player = joined("GroupRejoin")) {
            Carried packed = pack(player);
            go(player, this.away);
            give(player, ItemStack.of(Material.DIRT, 7));
            Carried there = carried(player);
            player.quit();

            player.join();
            // The test joins everybody in the main world: the items away have to be put away first
            settled(player);
            isTrue(carried(player).equals(packed), "home after the rejoin with " + carried(player));
            go(player, this.away);
            isTrue(carried(player).equals(there), "away after the rejoin with " + carried(player));
        }
    }

    private void losesOnlyTheItemsThere() throws Exception {
        try (TestPlayer player = joined("GroupDeath")) {
            Carried packed = pack(player);
            go(player, this.away);
            ItemStack dirt = ItemStack.of(Material.DIRT, 7);
            give(player, dirt);
            player.die();
            // At once: later they may lie in lava or in an unloaded chunk
            int dropped = player.act(() -> items(this.away).stream()
                    .filter(item -> item.getItemStack().isSimilar(dirt))
                    .mapToInt(item -> item.getItemStack().getAmount())
                    .sum());
            isTrue(dropped == 7, dropped + " of 7 dropped away");
            // Longer than the timer: nothing may be switched before the respawn
            TimeUnit.MILLISECONDS.sleep(LATER_MILLIS);
            // He comes back to the same place and would pick them up
            player.act(() -> {
                items(this.away).forEach(Item::remove);
                return true;
            });
            player.respawn();
            isTrue(player.act(() -> player.player().getWorld()).equals(this.home), "respawned away");
            settled(player);
            isTrue(carried(player).equals(packed), "home after the death with " + carried(player));
            go(player, this.away);
            isTrue(carried(player).isNothing(), "still has after the death: " + carried(player));
        }
    }

    /** With a database that was used before, nobody knows what he has away: he keeps his items and cannot use them. */
    private void locksWhileTheDatabaseIsSilent() throws Exception {
        Path used = this.core.getDataFolder().toPath().resolve("inventory").resolve("database-used");
        Files.createDirectories(used.getParent());
        Files.createFile(used);
        try (TestPlayer player = joined("GroupLocked")) {
            Carried packed = pack(player);
            player.teleport(this.away);
            TimeUnit.MILLISECONDS.sleep(LATER_MILLIS);
            isTrue(carried(player).equals(packed), "changed without the database: " + carried(player));
            int taken = player.act(() -> {
                player.click(player.ownSlot(3));
                return player.player().getItemOnCursor().getAmount();
            });
            isTrue(taken == 0, "the items are not locked");
            player.teleport(this.home);
            isTrue(carried(player).equals(packed), "changed on the way back: " + carried(player));
        }
    }
    // endregion

    // region Player
    private TestPlayer joined(String name) throws Exception {
        TestPlayer player = TestPlayer.joined(this.test, name);
        isTrue(carried(player).isNothing(), "not new");
        return player;
    }

    /** Things of every kind and in every part of the inventory. */
    private Carried pack(TestPlayer player) throws Exception {
        player.act(() -> {
            Player online = player.player();
            ItemStack sword = ItemStack.of(Material.DIAMOND_SWORD);
            sword.addEnchantment(Enchantment.SHARPNESS, 3);
            online.getInventory().setItem(0, sword);
            online.getInventory().setItem(3, ItemStack.of(Material.DIAMOND, 5));
            online.getInventory().setItem(35, ItemStack.of(Material.COBBLESTONE, 64));
            online.getInventory().setHelmet(ItemStack.of(Material.IRON_HELMET));
            online.getInventory().setItemInOffHand(ItemStack.of(Material.SHIELD));
            online.getEnderChest().setItem(0, ItemStack.of(Material.EMERALD));
            online.setLevel(12);
            online.setExp(0.5f);
            return true;
        });
        return carried(player);
    }

    private void give(TestPlayer player, ItemStack item) throws Exception {
        player.act(() -> player.player().getInventory().addItem(item.clone()));
    }

    /** Changes the world and waits until he may use his items there. */
    private void go(TestPlayer player, World world) throws Exception {
        player.teleport(world);
        settled(player);
    }

    /** The first switch waits for the database. */
    private void settled(TestPlayer player) throws Exception {
        String group = player.act(() -> player.player().getWorld().equals(this.home) ? "default" : AWAY);
        carriesGroup(player, group);
    }

    private void carriesGroup(TestPlayer player, String group) throws Exception {
        eventually(() -> player.act(() -> group.equals(markedGroup(player.player()))), "not in " + group);
    }

    /** The group of the items he carries, as his file says. */
    private static @Nullable String markedGroup(Player player) {
        return player.getPersistentDataContainer()
                .get(new NamespacedKey("cyberente", "inventory_group"), PersistentDataType.STRING);
    }

    private Carried carried(TestPlayer player) throws Exception {
        return player.act(() -> Carried.of(player.player()));
    }

    /** Not what the animals around drop. */
    private int onGround(World world) throws Exception {
        return this.test.onRegion(world.getSpawnLocation(), () -> (int) items(world).stream()
                .filter(item -> USED.contains(item.getItemStack().getType()))
                .count());
    }

    /** All that lie where he comes in; on the thread of that place. Folia knows no items of a whole world. */
    private static Collection<Item> items(World world) {
        return world.getNearbyEntitiesByType(Item.class, world.getSpawnLocation(), NEAR, world.getMaxHeight(), NEAR);
    }
    // endregion
}
