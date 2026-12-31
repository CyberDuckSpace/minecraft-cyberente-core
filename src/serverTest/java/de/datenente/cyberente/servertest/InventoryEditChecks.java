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

import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.hibernate.database.InventoryEditDatabase;
import de.datenente.cyberente.inventories.EditState;
import de.datenente.cyberente.inventories.EditStore.Seen;
import de.datenente.cyberente.inventories.InventoryEdit;
import de.datenente.cyberente.inventories.ItemContainer;
import de.datenente.cyberente.inventories.StoredEdit;
import java.util.List;
import java.util.UUID;

/** Changes of {@code /player} for offline players in the database. */
final class InventoryEditChecks {

    private final CoreServerTest test;
    private final CyberEnteCore core;

    InventoryEditChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
    }

    void run() {
        this.test.check("/player offline: a change sent again is stored once", this::storesARequestOnce);
    }

    /** After a lost answer the change is sent again; it must neither be lost nor doubled. */
    private void storesARequestOnce() {
        InventoryEditDatabase store = this.core.getDatabases().getInventoryEditDatabase();
        UUID player = UUID.randomUUID();
        InventoryEdit edit =
                new InventoryEdit(player, "Anna", ItemContainer.INVENTORY, InventoryEdit.CARRIED, 3, null, null);
        UUID request = UUID.randomUUID();
        Seen nothing = new Seen(0, 0);

        CoreServerTest.isTrue(store.addPending(edit, nothing, request), "not stored");
        CoreServerTest.isTrue(store.addPending(edit, nothing, request), "the second send is refused");
        List<StoredEdit> pending = store.pending(player);
        CoreServerTest.isTrue(pending.size() == 1, "stored " + pending.size() + " times");

        // Another change on what is no longer there
        CoreServerTest.isTrue(!store.addPending(edit, nothing, UUID.randomUUID()), "stored on old items");
        // Made on the join meanwhile: still stored
        store.finish(List.of(pending.getFirst().id()), EditState.APPLIED);
        CoreServerTest.isTrue(store.addPending(edit, nothing, request), "not stored after the join");
        CoreServerTest.isTrue(store.pending(player).isEmpty(), "pending again");
        CoreServerTest.isTrue(store.log(player, 0, 10).size() == 1, "logged twice");
    }
}
