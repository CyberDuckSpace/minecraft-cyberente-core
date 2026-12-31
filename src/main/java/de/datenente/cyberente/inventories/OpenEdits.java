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
import de.datenente.cyberente.inventories.OpenEdit.Content;
import de.datenente.cyberente.inventories.OwedItems.Owed;
import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The files of {@link OpenEdit}s in {@code inventory/edits/}, one per change: written before anything is sent and deleted
 * once the outcome is known, so a stop or a crash in between does not lose track of it. Player, key and items of the
 * editor are in the name, so the outcome can also be found if the content is broken. The content is never logged.
 */
final class OpenEdits {

    static final String FOLDER = "edits";
    private static final String SUFFIX = ".json";
    private static final String ID = "[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}";
    private static final Pattern NAME =
            Pattern.compile("(\\d+)\\.(" + ID + ")\\.(" + ID + ")(?:\\.(" + ID + "\\.\\d+))?\\.json");

    private static final String SCOPE = "scope";
    private static final String EDITOR = "editor";
    private static final String CONTAINER = "container";
    private static final String GROUP = "group";
    private static final String SLOT = "slot";
    private static final String BEFORE = "before";
    private static final String AFTER = "after";
    private static final String COPIED_AT = "copiedAt";
    private static final String LAST_EDIT = "lastEdit";

    private final Path folder;
    private final Path conflicts;
    private final OwedItems owedItems;
    private final Logger logger;
    /** First in the name: the changes of a player go out in the order they came. */
    private final AtomicLong number = new AtomicLong(System.currentTimeMillis());

    OpenEdits(Path inventoryFolder, OwedItems owedItems, Logger logger) {
        this.folder = inventoryFolder.resolve(FOLDER);
        this.conflicts = inventoryFolder.resolve(InventoryJournal.CONFLICT_FOLDER);
        this.owedItems = owedItems;
        this.logger = logger;
    }

    /** Afterwards the change is safe on the disk. */
    OpenEdit write(Content content, @Nullable Owed owed) throws IOException {
        UUID player = content.edit().player();
        UUID request = UUID.randomUUID();
        String name = this.number.incrementAndGet() + "." + player + "." + request
                + (owed == null ? "" : "." + owed.name()) + SUFFIX;
        OpenEdit open = new OpenEdit(this.folder.resolve(name), player, request, owed, content);
        InventoryJson.save(open.file(), toJson(content));
        return open;
    }

    /** The outcome is known. A file that cannot be deleted does no harm, see {@link PendingEdits#settle}. */
    void delete(OpenEdit open) {
        try {
            Files.deleteIfExists(open.file());
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not delete " + open.file(), ex);
        }
    }

    /** Keeps a broken file for the admin. */
    void setAside(OpenEdit open) {
        try {
            Files.createDirectories(this.conflicts);
            Path target = this.conflicts.resolve("broken-edit-" + open.file().getFileName());
            Files.move(open.file(), target, StandardCopyOption.REPLACE_EXISTING);
            this.logger.warning("Broken change kept as " + target);
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not move " + open.file(), ex);
        }
    }

    /** What the last run of the server left behind, oldest first. */
    List<OpenEdit> readAll() {
        List<OpenEdit> edits = new ArrayList<>();
        if (Files.notExists(this.folder)) return edits;
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(this.folder, "*" + SUFFIX)) {
            paths.forEach(files::add);
        } catch (IOException | DirectoryIteratorException ex) {
            this.logger.log(Level.SEVERE, "Could not list " + this.folder + ", its changes stay open", ex);
        }
        files.sort(null);
        for (Path file : files) {
            Matcher name = NAME.matcher(file.getFileName().toString());
            if (!name.matches()) {
                this.logger.warning("Not an open change: " + file);
                continue;
            }
            UUID player = UUID.fromString(name.group(2));
            Owed owed = name.group(4) == null ? null : this.owedItems.hold(name.group(4));
            edits.add(new OpenEdit(file, player, UUID.fromString(name.group(3)), owed, this.content(file, player)));
        }
        return edits;
    }

    private @Nullable Content content(Path file, UUID player) {
        try {
            return fromJson(InventoryJson.read(file), player);
        } catch (IOException | RuntimeException ex) {
            // Without the exception: its text may quote the file
            this.logger.severe("Unreadable change " + file + " ("
                    + ex.getClass().getSimpleName() + "): it is not made, unless the database has it already");
            return null;
        }
    }

    private static JsonObject toJson(Content content) {
        InventoryEdit edit = content.edit();
        JsonObject json = new JsonObject();
        json.addProperty(SCOPE, content.scope());
        json.addProperty(EDITOR, edit.editor());
        json.addProperty(CONTAINER, edit.container().name());
        json.addProperty(GROUP, edit.group());
        json.addProperty(SLOT, edit.slot());
        json.addProperty(BEFORE, edit.before());
        json.addProperty(AFTER, edit.after());
        json.addProperty(COPIED_AT, content.seen().copiedAt());
        json.addProperty(LAST_EDIT, content.seen().lastEdit());
        return json;
    }

    /** Throws what Gson and the missing values throw. */
    private static Content fromJson(JsonObject json, UUID player) {
        InventoryEdit edit = new InventoryEdit(
                player,
                json.get(EDITOR).getAsString(),
                ItemContainer.valueOf(json.get(CONTAINER).getAsString()),
                json.get(GROUP).getAsString(),
                json.get(SLOT).getAsInt(),
                item(json, BEFORE),
                item(json, AFTER));
        EditStore.Seen seen = new EditStore.Seen(
                json.get(COPIED_AT).getAsLong(), json.get(LAST_EDIT).getAsLong());
        return new Content(json.get(SCOPE).getAsString(), edit, seen);
    }

    /** An empty slot is written as null; a missing one means that the file is not whole. */
    private static @Nullable String item(JsonObject json, String key) {
        JsonElement item = json.get(key);
        if (item == null) throw new IllegalStateException("No " + key);
        return item.isJsonNull() ? null : item.getAsString();
    }
}
