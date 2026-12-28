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

import de.datenente.cyberente.utils.configuration.JsonDocument;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * {@code plugins/CyberEnte-Core/npcs.json}: what the NPCs of this server do and where they stand. The only truth about
 * them: the entities have nothing but a mark, so nobody can bring an NPC with a command into the world, for example with
 * an item of the creative mode. From any thread.
 */
final class NpcsFile extends JsonDocument<NpcsObject> {

    static final String FILE_NAME = "npcs.json";

    private final Executor writer;
    private final Object writing = new Object();
    private boolean changed;

    /** @param writer runs what writes the file */
    NpcsFile(Logger logger, Path dataDirectory, Executor writer) {
        super(logger, dataDirectory, NpcsObject.class, FILE_NAME);
        this.writer = writer;
    }

    @Override
    protected NpcsObject newStorage() {
        return new NpcsObject();
    }

    /** What somebody wrote by hand may be incomplete. */
    @Override
    public void loadContent() {
        Map<String, SavedNpc> npcs = new LinkedHashMap<>();
        int next = Math.max(1, this.getStorage().getNextNumber());
        if (this.getStorage().getNpcs() != null) {
            for (Map.Entry<String, SavedNpc> entry : this.getStorage().getNpcs().entrySet()) {
                SavedNpc npc = entry.getValue();
                if (npc == null || npc.place() == null) continue;
                npcs.put(entry.getKey(), npc.withKind(orEmpty(npc.kind()), orEmpty(npc.target())));
                next = Math.max(next, npc.number() + 1);
            }
        }
        this.getStorage().setNpcs(npcs);
        this.getStorage().setNextNumber(next);
    }

    private static String orEmpty(String text) {
        return text == null ? "" : text;
    }

    // region Reading
    synchronized Optional<SavedNpc> find(String id) {
        return Optional.ofNullable(this.getStorage().getNpcs().get(id));
    }

    /** The id of the NPC with this number. */
    synchronized Optional<String> idOf(int number) {
        return this.getStorage().getNpcs().entrySet().stream()
                .filter(entry -> entry.getValue().number() == number)
                .map(Map.Entry::getKey)
                .findFirst();
    }

    /** Ids and NPCs by number. */
    synchronized List<Map.Entry<String, SavedNpc>> all() {
        return this.getStorage().getNpcs().entrySet().stream()
                .map(Map.Entry::copyOf)
                .sorted(Comparator.comparingInt(entry -> entry.getValue().number()))
                .toList();
    }
    // endregion

    // region Changes
    SavedNpc add(String id, String kind, String target, NpcPlace place) {
        SavedNpc npc;
        synchronized (this) {
            int number = this.getStorage().getNextNumber();
            npc = new SavedNpc(number, kind, target, null, null, place);
            this.getStorage().setNextNumber(number + 1);
            this.getStorage().getNpcs().put(id, npc);
            this.changed = true;
        }
        this.writer.execute(this::write);
        return npc;
    }

    /** Nothing if there is no such NPC. */
    void change(String id, UnaryOperator<SavedNpc> change) {
        synchronized (this) {
            SavedNpc before = this.getStorage().getNpcs().get(id);
            if (before == null) return;
            SavedNpc after = change.apply(before);
            if (after.equals(before)) return;
            this.getStorage().getNpcs().put(id, after);
            this.changed = true;
        }
        this.writer.execute(this::write);
    }

    Optional<SavedNpc> remove(String id) {
        SavedNpc removed;
        synchronized (this) {
            removed = this.getStorage().getNpcs().remove(id);
            if (removed == null) return Optional.empty();
            this.changed = true;
        }
        this.writer.execute(this::write);
        return Optional.of(removed);
    }
    // endregion

    /** Writes what is not written yet. The NPCs ask while the disk is busy, so that is outside of their lock. */
    void write() {
        synchronized (this.writing) {
            String json;
            synchronized (this) {
                if (!this.changed) return;
                this.changed = false;
                json = this.getGson().toJson(this.getStorage());
            }
            try {
                JsonFiles.replace(this.getFile().toPath(), json);
            } catch (IOException ex) {
                this.getPluginLogger().log(Level.SEVERE, "Could not save " + this.getFile(), ex);
                synchronized (this) {
                    this.changed = true;
                }
            }
        }
    }
}
