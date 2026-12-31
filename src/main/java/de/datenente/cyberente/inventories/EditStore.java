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

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tables of the copies and changes. Blocking: call it on the database executor only, in the {@link PlayerQueue}. */
public interface EditStore {

    /**
     * What the editor of an offline player saw. A change is only accepted if this is still true.
     *
     * @param lastEdit id of the newest pending change, 0 without one
     */
    record Seen(long copiedAt, long lastEdit) {}

    void saveCopy(InventoryCopy copy);

    Optional<InventoryCopy> copy(UUID player);

    /** Changes to make on the next join, oldest first. */
    List<StoredEdit> pending(UUID player);

    void add(InventoryEdit edit, EditState state);

    /**
     * Safe to send again: a change stored under {@code request} before is not stored twice.
     *
     * @return whether the change under this key is stored; false if something changed since {@code seen}, nothing is
     *     stored then
     */
    boolean addPending(InventoryEdit edit, Seen seen, UUID request);

    /** Whether a change was stored under this key, for any inventories. */
    boolean isStored(UUID request);

    /** Whether work can reach the database now; without a connection nothing is sent. */
    boolean isConnected();

    /** Closed for good: no answer will come any more. */
    boolean isClosed();

    void finish(Collection<Long> edits, EditState state);

    /** Newest first. */
    List<StoredEdit> log(UUID player, int first, int limit);
}
