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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Items that are on their way to or from an editor of {@code /player}, one file per trade in {@code inventory/owed/}.
 * The file goes away once the editor has the items; what a crash, a server stop or a quit leaves behind is handed out on
 * the next join. After a crash in the middle of a trade an item may exist twice, but none is lost.
 */
final class OwedItems {

    static final String FOLDER = "owed";
    private static final String SUFFIX = ".json";
    private static final String ITEMS = "items";

    /** One trade, open until {@link #done} or {@link #leave}. */
    record Owed(Path file, UUID player) {}

    private final Path folder;
    private final Logger logger;
    private final Set<Path> open = ConcurrentHashMap.newKeySet();
    private final AtomicLong number = new AtomicLong(System.currentTimeMillis());

    OwedItems(Path inventoryFolder, Logger logger) {
        this.folder = inventoryFolder.resolve(FOLDER);
        this.logger = logger;
    }

    /** Afterwards the items are safe on the disk. */
    Owed open(UUID player, List<ItemStack> items) throws IOException {
        Owed owed = new Owed(this.folder.resolve(player + "." + this.number.incrementAndGet() + SUFFIX), player);
        this.open.add(owed.file());
        try {
            save(owed.file(), items);
        } catch (IOException ex) {
            this.open.remove(owed.file());
            throw ex;
        }
        return owed;
    }

    /** From now on only this item is owed. */
    void reduce(Owed owed, ItemStack item) {
        try {
            save(owed.file(), List.of(item));
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Could not write " + owed.file() + ", it may hold items too many", ex);
        }
    }

    /** The player has everything. */
    void done(Owed owed) {
        this.delete(owed.file());
        this.open.remove(owed.file());
    }

    /** Hands the items out with the next {@link #handOut}. */
    void leave(Owed owed) {
        this.open.remove(owed.file());
    }

    /** Gives a player what is left from closed trades. On the player's thread, not while they are dead. */
    void handOut(Player player) {
        for (Path file : this.files(player.getUniqueId())) {
            if (this.open.contains(file)) continue;
            try {
                for (ItemStack item : read(file)) give(player, item);
            } catch (IOException ex) {
                this.logger.log(Level.SEVERE, "Unreadable items for " + player.getName() + " in " + file, ex);
                continue;
            }
            player.saveData();
            this.delete(file);
            this.logger.info(player.getName() + " got back the items of an interrupted /player change");
        }
    }

    /** The player's items were emptied: these are gone, too. */
    void drop(Player player) {
        for (Path file : this.files(player.getUniqueId())) {
            if (!this.open.contains(file)) this.delete(file);
        }
    }

    /** What does not fit falls to the ground. */
    static void give(Player player, ItemStack item) {
        for (ItemStack rest : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItem(player.getLocation(), rest);
        }
    }

    private List<Path> files(UUID player) {
        List<Path> files = new ArrayList<>();
        if (Files.notExists(this.folder)) return files;
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(this.folder, player + ".*" + SUFFIX)) {
            paths.forEach(files::add);
        } catch (IOException | DirectoryIteratorException ex) {
            this.logger.log(Level.SEVERE, "Could not list " + this.folder, ex);
        }
        return files;
    }

    private static void save(Path file, List<ItemStack> items) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty(ITEMS, ItemCodec.encode(items.toArray(ItemStack[]::new)));
        InventoryJson.save(file, json);
    }

    private static List<ItemStack> read(Path file) throws IOException {
        JsonElement text = InventoryJson.read(file).get(ITEMS);
        if (text == null || !text.isJsonPrimitive()) throw new IOException("No items in the file");
        List<ItemStack> items = new ArrayList<>();
        for (@Nullable ItemStack item : ItemCodec.decode(text.getAsString())) {
            if (item != null) items.add(item);
        }
        return items;
    }

    private void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Could not delete " + file + ", its items will be handed out again", ex);
        }
    }
}
