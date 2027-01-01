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

import static de.datenente.cyberente.servertest.ServerTestPlugin.await;
import static de.datenente.cyberente.servertest.ServerTestPlugin.eventually;
import static de.datenente.cyberente.servertest.ServerTestPlugin.isTrue;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.inventories.InventoryAccess;
import de.datenente.cyberente.inventories.ItemContainer;
import de.datenente.cyberente.inventories.ViewedItems;
import de.datenente.cyberente.inventories.ViewedItems.Found;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.modes.PlayModes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/** Every mode has its own ender chest: nothing gets from one into the other, and nothing is lost or doubled. */
final class EnderChestChecks {

    private static final String ID = "servertest_chest";
    private static final NamespacedKey MARK = new NamespacedKey("cyberente", "ender_chest_mode");
    private static final ItemStack HOME = ItemStack.of(Material.DIAMOND, 7);
    private static final ItemStack AWAY = ItemStack.of(Material.EMERALD, 5);
    private static final int SLOT = 4;
    private static final int OTHER_SLOT = 11;
    /** Longer than the timer that looks for missed switches. */
    private static final long LATER_MILLIS = 1500;

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final PlayModes modes;

    private World home;
    private World away;
    private World alsoHome;
    private PlayMode mode;

    EnderChestChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
        this.modes = core.getPlayModes();
    }

    void run() {
        this.home = Bukkit.getWorlds().get(0);
        this.away = Bukkit.getWorlds().get(1);
        this.alsoHome = Bukkit.getWorlds().get(2);
        WorldsConfig worlds = this.core.getWorldsConfig();
        try {
            this.test.check("ender chest: a mode is added", () -> {
                this.mode = this.test.onServer(() -> {
                    // Another inventory, but no other mode
                    worlds.addWorldGroup(ID + "_home", this.alsoHome.getName());
                    return this.modes.register(ID, "Testmodus", List.of(this.away.getName()));
                });
                isTrue(this.modes.of(this.alsoHome).isMain(), "the group is in the new mode");
            });
            if (this.mode == null) return;
            this.test.check("ender chest: the old one stays in the main mode, each mode has its own", this::isApart);
            this.test.check("ender chest: a rejoin in another mode brings the right one", this::survivesARejoin);
            this.test.check("ender chest: an open one closes, the cursor stays in its mode", this::closesAnOpenOne);
            this.test.check("ender chest: a group that gets another mode gets its chest", this::followsTheGroup);
            if (CoreServerTest.DATABASE) {
                this.test.check("ender chest: /player online", this::isChangedOnline);
                this.test.check("ender chest: /player offline", this::isChangedOffline);
            } else {
                this.test.check("ender chest: a silent database keeps it and locks it", this::waitsForTheDatabase);
            }
        } finally {
            worlds.removeWorldGroup(ID);
            worlds.removeWorldGroup(ID + "_home");
            worlds.getModes().clear();
            worlds.save();
            this.modes.start(worlds);
        }
    }

    // region Checks
    private void isApart() throws Exception {
        try (TestPlayer player = TestPlayer.joined(this.test, "ChestApart")) {
            put(player, SLOT, HOME);
            isTrue(
                    player.act(
                            () -> !player.player().getPersistentDataContainer().has(MARK)),
                    "not like a player from before");
            go(player, this.alsoHome);
            has(player, 7, 0);
            go(player, this.away);
            has(player, 0, 0);
            put(player, SLOT, AWAY);
            for (int round = 0; round < 3; round++) {
                go(player, round == 1 ? this.alsoHome : this.home);
                has(player, 7, 0);
                isTrue(HOME.equals(chest(player, SLOT)), "another slot");
                go(player, this.away);
                has(player, 0, 5);
            }
            TimeUnit.MILLISECONDS.sleep(LATER_MILLIS);
            has(player, 0, 5);
            isTrue(opensChest(player), "stays shut");
        }
    }

    /** The test joins everybody in the main world. */
    private void survivesARejoin() throws Exception {
        try (TestPlayer player = TestPlayer.joined(this.test, "ChestRejoin")) {
            put(player, SLOT, HOME);
            go(player, this.away);
            put(player, SLOT, AWAY);
            for (int round = 0; round < 2; round++) {
                player.quit();
                player.join();
                settled(player, this.home);
                has(player, 7, 0);
                go(player, this.away);
                has(player, 0, 5);
            }
        }
    }

    private void closesAnOpenOne() throws Exception {
        try (TestPlayer player = TestPlayer.joined(this.test, "ChestOpen")) {
            put(player, SLOT, HOME);
            go(player, this.away);
            put(player, SLOT, AWAY);
            put(player, OTHER_SLOT, AWAY);
            int held = player.act(() -> {
                player.player().openInventory(player.player().getEnderChest());
                player.click(SLOT);
                return player.player().getItemOnCursor().getAmount();
            });
            isTrue(held == 5, "holds " + held);
            go(player, this.home);
            has(player, 7, 0);
            isTrue(player.act(() -> player.player().getItemOnCursor().isEmpty()), "took the cursor along");
            go(player, this.away);
            has(player, 0, 10);
            isTrue(chest(player, SLOT) == null && AWAY.equals(chest(player, OTHER_SLOT)), "not in the inventory");
        }
    }

    /** Without a change of the world or of the inventory, and while he looks into it. */
    private void followsTheGroup() throws Exception {
        WorldsConfig worlds = this.core.getWorldsConfig();
        try (TestPlayer player = TestPlayer.joined(this.test, "ChestGroup")) {
            go(player, this.alsoHome);
            put(player, SLOT, HOME);
            player.act(() -> player.player().getInventory().addItem(AWAY.clone()));
            player.act(() -> player.player().openInventory(player.player().getEnderChest()));
            try {
                this.test.onServer(() -> {
                    worlds.addMode(ID, ID + "_home");
                    this.modes.start(worlds);
                    return true;
                });
                settled(player, this.alsoHome);
                has(player, 0, 5);
                isTrue(player.act(() -> chestIsShut(player)), "still open");
            } finally {
                this.test.onServer(() -> {
                    worlds.getModes().get(ID).remove(ID + "_home");
                    this.modes.start(worlds);
                    return true;
                });
            }
            settled(player, this.alsoHome);
            has(player, 7, 5);
        }
    }

    private void isChangedOnline() throws Exception {
        try (TestPlayer editor = TestPlayer.joined(this.test, "ChestEditor");
                TestPlayer player = TestPlayer.joined(this.test, "ChestOnline")) {
            put(player, SLOT, HOME);
            go(player, this.away);
            put(player, SLOT, AWAY);

            ViewedItems here = read(editor, player, null);
            isTrue(here.carried() && here.online() && this.mode.equals(here.mode()), "shows " + here);
            isTrue(here.modes().equals(List.of(PlayMode.MAIN, this.mode)), "modes " + here.modes());
            isTrue(here.groups().stream().noneMatch(group -> group.startsWith("?")), "groups " + here.groups());
            isTrue(AWAY.equals(here.contents()[SLOT]), "other items here");
            ViewedItems there = read(editor, player, PlayMode.MAIN);
            isTrue(!there.carried() && HOME.equals(there.contents()[SLOT]), "other items at home");

            replace(editor, player, here, SLOT, ItemStack.of(Material.EMERALD, 1), true);
            replace(editor, player, there, SLOT, ItemStack.of(Material.DIAMOND, 2), true);
            // He saw what is gone by now
            replace(editor, player, there, SLOT, null, false);
            has(player, 0, 1);

            // What was live is stored now: the answer from before still finds the right chest
            ViewedItems before = read(editor, player, this.mode);
            go(player, this.home);
            has(player, 2, 0);
            replace(editor, player, before, SLOT, AWAY, true);
            has(player, 2, 0);
            go(player, this.away);
            has(player, 0, 5);
        }
    }

    private void isChangedOffline() throws Exception {
        try (TestPlayer editor = TestPlayer.joined(this.test, "ChestEditor2");
                TestPlayer player = TestPlayer.joined(this.test, "ChestOffline")) {
            put(player, SLOT, HOME);
            go(player, this.away);
            put(player, SLOT, AWAY);
            player.quit();

            eventually(() -> offline(editor, player, null) != null, "no copy");
            ViewedItems last = offline(editor, player, null);
            isTrue(last.carried() && this.mode.equals(last.mode()), "shows " + last);
            isTrue(AWAY.equals(last.contents()[SLOT]), "other items where he was");
            replace(editor, player, last, SLOT, ItemStack.of(Material.EMERALD, 1), true);
            ViewedItems other = offline(editor, player, PlayMode.MAIN);
            isTrue(!other.carried() && HOME.equals(other.contents()[SLOT]), "other items at home");
            replace(editor, player, other, OTHER_SLOT, ItemStack.of(Material.DIAMOND, 3), true);
            isTrue(
                    offline(editor, player, PlayMode.MAIN).contents()[OTHER_SLOT] != null
                            && offline(editor, player, this.mode).contents()[OTHER_SLOT] == null,
                    "the change is in both");

            player.join();
            settled(player, this.home);
            eventually(() -> diamonds(player) == 10, "the change at home is missing");
            go(player, this.away);
            eventually(() -> emeralds(player) == 1, "the change there is missing");
            has(player, 0, 1);
            TimeUnit.MILLISECONDS.sleep(LATER_MILLIS);
            go(player, this.home);
            has(player, 10, 0);
        }
    }

    private void waitsForTheDatabase() throws Exception {
        Path used = this.core.getDataFolder().toPath().resolve("inventory").resolve("database-used");
        Files.createDirectories(used.getParent());
        Files.createFile(used);
        try (TestPlayer player = TestPlayer.joined(this.test, "ChestSilent")) {
            put(player, SLOT, HOME);
            player.teleport(this.away);
            TimeUnit.MILLISECONDS.sleep(LATER_MILLIS);
            has(player, 7, 0);
            isTrue(!opensChest(player), "opens in the wrong mode");
            player.teleport(this.home);
            eventually(() -> opensChest(player), "stays shut at home");
            has(player, 7, 0);
        } finally {
            Files.delete(used);
        }
    }
    // endregion

    // region Player
    private void go(TestPlayer player, World world) throws Exception {
        player.teleport(world);
        settled(player, world);
    }

    private void settled(TestPlayer player, World world) throws Exception {
        PlayMode wanted = this.modes.of(world);
        String group = this.core.getWorldsConfig().getWorldGroupKey(world.getName());
        NamespacedKey groupMark = new NamespacedKey("cyberente", "inventory_group");
        eventually(
                () -> player.act(() -> {
                    String mark = player.player()
                            .getPersistentDataContainer()
                            .getOrDefault(MARK, PersistentDataType.STRING, PlayMode.MAIN.id());
                    String items =
                            player.player().getPersistentDataContainer().get(groupMark, PersistentDataType.STRING);
                    return wanted.id().equals(mark) && (group == null ? "default" : group).equals(items);
                }),
                "not in " + wanted);
    }

    private static void put(TestPlayer player, int slot, ItemStack item) throws Exception {
        player.act(() -> {
            player.player().getEnderChest().setItem(slot, item.clone());
            return true;
        });
    }

    private static @Nullable ItemStack chest(TestPlayer player, int slot) throws Exception {
        return player.act(() -> player.player().getEnderChest().getItem(slot));
    }

    private static int diamonds(TestPlayer player) throws Exception {
        return player.act(() -> player.count(HOME));
    }

    private static int emeralds(TestPlayer player) throws Exception {
        return player.act(() -> player.count(AWAY));
    }

    /** Inventory, cursor and ender chest. */
    private static void has(TestPlayer player, int diamonds, int emeralds) throws Exception {
        isTrue(
                diamonds(player) == diamonds && emeralds(player) == emeralds,
                diamonds(player) + " diamonds and " + emeralds(player) + " emeralds instead of " + diamonds + " and "
                        + emeralds);
    }

    private static boolean chestIsShut(TestPlayer player) {
        Inventory top = player.player().getOpenInventory().getTopInventory();
        return !top.equals(player.player().getEnderChest());
    }

    private static boolean opensChest(TestPlayer player) throws Exception {
        return player.act(() -> {
            player.player().openInventory(player.player().getEnderChest());
            boolean opened = !chestIsShut(player);
            player.player().closeInventory();
            return opened;
        });
    }
    // endregion

    // region /player
    private InventoryAccess access() {
        return this.core.getGroupInventories().access();
    }

    private ViewedItems read(TestPlayer editor, TestPlayer player, @Nullable PlayMode of) throws Exception {
        ViewedItems.Answer answer = await(editor.act(() -> access().readEnderChest(editor.player(), player.id(), of)));
        if (answer instanceof Found found) return found.items();
        throw new AssertionError("no items: " + answer);
    }

    /** Null until the copy of the quit is there. */
    private @Nullable ViewedItems offline(TestPlayer editor, TestPlayer player, @Nullable PlayMode of)
            throws Exception {
        // As the released CyberEnte asks
        ViewedItems.Answer answer = await(editor.act(() -> of == null
                ? access().read(editor.player(), player.id(), ItemContainer.ENDER_CHEST, null)
                : access().readEnderChest(editor.player(), player.id(), of)));
        return answer instanceof Found found && !found.items().online() ? found.items() : null;
    }

    private void replace(
            TestPlayer editor, TestPlayer player, ViewedItems seen, int slot, @Nullable ItemStack item, boolean wanted)
            throws Exception {
        boolean done = await(editor.act(() -> access().replace(editor.player(), player.id(), seen, slot, item)));
        isTrue(done == wanted, wanted ? "not changed" : "changed what he did not see");
    }
    // endregion
}
