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

import java.io.IOException;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Swaps the items of a player for those of another world group. The order keeps the items safe: decode the new ones,
 * write the old ones to the journal, only then replace them, and let the database follow.
 */
final class GroupSwitch {

    enum Outcome {
        UNCHANGED,
        SWITCHED,
        /** The items of the other group are not known yet. */
        WAITING,
        UNREADABLE,
        /** The carried items could not be saved or replaced. */
        FAILED;

        /** Whether the player still carries the items of another group than the one they are in. */
        boolean isStuck() {
            return this == WAITING || this == UNREADABLE || this == FAILED;
        }
    }

    private final InventoryJournal journal;
    private final LongSupplier clock;
    private final Consumer<InventoryWrite> database;
    private final Logger logger;

    /**
     * @param clock current time in milliseconds, the source of the versions
     * @param database stores a journaled write in the background
     */
    GroupSwitch(InventoryJournal journal, LongSupplier clock, Consumer<InventoryWrite> database, Logger logger) {
        this.journal = journal;
        this.clock = clock;
        this.database = database;
        this.logger = logger;
    }

    /**
     * Changes the items of a group the player is not in.
     *
     * @throws IOException if they are not safe on the disk; nothing changed then
     */
    void store(UUID player, PlayerSlots slots, String group, GroupItems items) throws IOException {
        long base = slots.version(group);
        InventoryWrite write =
                new InventoryWrite(player, group, items, base, Math.max(this.clock.getAsLong(), base + 1));
        this.journal.write(write);
        slots.left(write);
        this.database.accept(write);
    }

    Outcome run(UUID player, PlayerSlots slots, Carrier carrier, String target) {
        String held = carrier.group();
        if (target.equals(held)) return Outcome.UNCHANGED;

        Runnable replaceItems;
        try {
            switch (slots.find(target)) {
                case Slot.Stored stored -> replaceItems = carrier.prepare(stored.items());
                case Slot.Empty empty -> replaceItems = carrier.prepare(null);
                case Slot.Unknown unknown -> {
                    return Outcome.WAITING;
                }
                case Slot.Unreadable unreadable -> {
                    return Outcome.UNREADABLE;
                }
            }
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Items of " + player + " in world group " + target + " are unreadable", ex);
            return Outcome.UNREADABLE;
        }

        InventoryWrite write;
        try {
            long base = slots.version(held);
            long version = Math.max(this.clock.getAsLong(), base + 1);
            write = new InventoryWrite(player, held, carrier.read(), base, version);
            this.journal.write(write);
        } catch (IOException | RuntimeException | LinkageError ex) {
            this.logger.log(Level.SEVERE, player + " keeps the items of world group " + held + " in " + target, ex);
            return Outcome.FAILED;
        }

        slots.left(write);
        try {
            replaceItems.run();
        } catch (RuntimeException ex) {
            this.logger.log(Level.SEVERE, player + " could not get the items of world group " + target, ex);
            return Outcome.FAILED;
        } finally {
            // Also after a failure: the player's file owns the group then, the row only gets a fresh copy
            this.database.accept(write);
        }
        carrier.setGroup(target);
        carrier.saveFile();
        if (held.equals(FirstGroup.UNKNOWN_GROUP)) {
            this.logger.warning("The last world of " + player + " is missing. The items from there are stored as world"
                    + " group " + held + " in the table group_inventories.");
        }
        return Outcome.SWITCHED;
    }
}
