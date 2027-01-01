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

import com.google.gson.JsonObject;
import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.hibernate.database.InventoryEditDatabase;
import de.datenente.cyberente.inventories.EditStore.Seen;
import de.datenente.cyberente.inventories.InventoryCopy;
import de.datenente.cyberente.inventories.InventoryEdit;
import de.datenente.cyberente.inventories.ItemContainer;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.serverdata.DataKind;
import de.datenente.cyberente.utils.serialization.NbtInventory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Changes of {@code /player} that a crash left open, with what is on the disk then: the editor gets the item exactly when
 * the player loses it. {@link #prepare} runs before the inventories start.
 */
final class OpenEditChecks {

    private static final int SLOT = 3;
    private static final int AMOUNT = 5;
    private static final long COPIED_AT = 1_000L;
    private static final long LATER_MILLIS = 1000;

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final Path folder;
    private int trades;

    private Case lost;
    private Case committed;
    private Case changed;

    OpenEditChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
        this.folder = core.getDataFolder().toPath().resolve("inventory");
    }

    /**
     * Both were here before the crash. The editor has put one item in and wants what was in the slot.
     *
     * @param there what the player has in the slot
     * @param paid what the editor does not have any more
     */
    private record Case(TestPlayer player, TestPlayer editor, ItemStack there, ItemStack paid) {

        private static Case of(CoreServerTest test, String name, Material there, Material paid) throws Exception {
            return new Case(
                    TestPlayer.joined(test, name + "Player"),
                    TestPlayer.joined(test, name + "Editor"),
                    ItemStack.of(there, AMOUNT),
                    ItemStack.of(paid, AMOUNT));
        }
    }

    void prepare() {
        this.test.check("/player offline: a crash leaves three changes open", () -> {
            Seen seen = new Seen(COPIED_AT, 0);
            // The change never reached the database
            this.lost = newCase("Lost", Material.DIAMOND, Material.DIRT);
            leaveOpen(this.lost, UUID.randomUUID(), seen);
            // It did, only the answer was missing
            this.committed = newCase("Commit", Material.EMERALD, Material.GRAVEL);
            UUID request = UUID.randomUUID();
            isTrue(store().addPending(edit(this.committed), seen, request), "not stored");
            leaveOpen(this.committed, request, seen);
            // The player's items are not what the editor saw
            this.changed = newCase("Change", Material.GOLD_INGOT, Material.SAND);
            leaveOpen(this.changed, UUID.randomUUID(), new Seen(COPIED_AT - 1, 0));
        });
    }

    void run() {
        this.test.check("/player offline: a change that was lost in a crash is made", () -> swapped(this.lost));
        this.test.check(
                "/player offline: a change without an answer before a crash is made once",
                () -> swapped(this.committed));
        this.test.check("/player offline: after an outdated change both keep what they had", () -> kept(this.changed));
        this.test.check("/player offline: nothing is left of the open changes", () -> {
            for (String name : List.of("edits", "owed")) {
                try (Stream<Path> files = Files.list(this.folder.resolve(name))) {
                    isTrue(files.findAny().isEmpty(), "still files in " + name);
                }
            }
        });
    }

    private void swapped(Case open) throws Exception {
        endsWith(open, open.paid(), open.there());
    }

    private void kept(Case open) throws Exception {
        endsWith(open, open.there(), open.paid());
    }

    /** Each has only this, once, also after they came back again. */
    private void endsWith(Case open, ItemStack player, ItemStack editor) throws Exception {
        ItemStack notPlayer = player.equals(open.paid()) ? open.there() : open.paid();
        ItemStack notEditor = editor.equals(open.paid()) ? open.there() : open.paid();
        open.player().join();
        open.editor().join();
        try {
            eventually(
                    () -> count(open.player(), player) == AMOUNT && count(open.editor(), editor) == AMOUNT,
                    "the items did not arrive");
            open.player().quit();
            open.editor().quit();
            open.editor().join();
            open.player().join();
            TimeUnit.MILLISECONDS.sleep(LATER_MILLIS);
            isTrue(
                    count(open.player(), player) == AMOUNT && count(open.editor(), editor) == AMOUNT,
                    "the items are gone or doubled later");
            isTrue(
                    count(open.player(), notPlayer) == 0 && count(open.editor(), notEditor) == 0,
                    "one of them has the item of the other as well");
        } finally {
            open.player().close();
            open.editor().close();
        }
    }

    private int count(TestPlayer player, ItemStack item) throws Exception {
        return player.act(() -> player.count(item));
    }

    // region What the crash leaves
    private Case newCase(String name, Material there, Material paid) throws Exception {
        Case open = Case.of(this.test, name, there, paid);
        open.player().act(() -> {
            open.player().player().getInventory().setItem(SLOT, open.there().clone());
            return true;
        });
        open.player().quit();
        open.editor().quit();
        ItemStack[] contents = new ItemStack[ItemContainer.INVENTORY.size()];
        contents[SLOT] = open.there();
        ItemStack[] enderChest = new ItemStack[ItemContainer.ENDER_CHEST.size()];
        store().saveCopy(new InventoryCopy(
                open.player().id(), "default", text(contents), text(enderChest), PlayMode.MAIN, COPIED_AT));
        return open;
    }

    private static InventoryEdit edit(Case open) throws IOException {
        return new InventoryEdit(
                open.player().id(),
                "Editor",
                ItemContainer.INVENTORY,
                InventoryEdit.CARRIED,
                SLOT,
                text(open.there()),
                text(open.paid()));
    }

    private void leaveOpen(Case open, UUID request, Seen seen) throws IOException {
        String trade = open.editor().id() + "." + ++this.trades;
        JsonObject owed = new JsonObject();
        owed.addProperty("paid", text(open.paid()));
        owed.addProperty("gained", text(open.there()));
        write("owed", trade + ".json", owed);

        InventoryEdit edit = edit(open);
        JsonObject json = new JsonObject();
        json.addProperty("scope", this.core.getCoreConfig().getDataScopes().key(DataKind.INVENTORIES));
        json.addProperty("editor", edit.editor());
        json.addProperty("container", edit.container().name());
        json.addProperty("group", edit.group());
        json.addProperty("slot", edit.slot());
        json.addProperty("before", edit.before());
        json.addProperty("after", edit.after());
        json.addProperty("copiedAt", seen.copiedAt());
        json.addProperty("lastEdit", seen.lastEdit());
        write("edits", this.trades + "." + edit.player() + "." + request + "." + trade + ".json", json);
    }

    private void write(String kind, String name, JsonObject json) throws IOException {
        Path file = this.folder.resolve(kind).resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, json.toString());
    }

    private static String text(ItemStack... items) throws IOException {
        return NbtInventory.itemStackArrayToBase64(items);
    }

    private InventoryEditDatabase store() {
        return this.core.getDatabases().getInventoryEditDatabase();
    }
    // endregion
}
