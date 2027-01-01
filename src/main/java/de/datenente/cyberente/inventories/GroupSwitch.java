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

import de.datenente.cyberente.inventories.Carrier.Replacement;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Swaps the items of a player for those of another world group, and the ender chest for that of another mode. The order keeps the items safe: decode the new ones,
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

    /**
     * Something a player has with him, and where what he should have belongs.
     *
     * @param target world group or name of an ender chest
     */
    record Part(Carrier carrier, String target) {

        private boolean isDue() {
            return !this.target.equals(this.carrier.group());
        }

        @Override
        public String toString() {
            return this.carrier.group() + " -> " + this.target;
        }
    }

    /**
     * All or nothing: after a failure every part is as before.
     *
     * @param parts in the same player file
     */
    Outcome run(UUID player, PlayerSlots slots, List<Part> parts) {
        List<Part> due = parts.stream().filter(Part::isDue).toList();
        if (due.isEmpty()) return Outcome.UNCHANGED;

        List<Replacement> replacements = new ArrayList<>();
        for (Part part : due) {
            try {
                switch (slots.find(part.target())) {
                    case Slot.Stored stored -> replacements.add(part.carrier().prepare(stored.items()));
                    case Slot.Empty empty -> replacements.add(part.carrier().prepare(null));
                    case Slot.Unknown unknown -> {
                        return Outcome.WAITING;
                    }
                    case Slot.Unreadable unreadable -> {
                        return Outcome.UNREADABLE;
                    }
                }
            } catch (IOException ex) {
                this.logger.log(Level.SEVERE, "Items of " + player + " are unreadable: " + part, ex);
                return Outcome.UNREADABLE;
            }
        }

        List<InventoryWrite> writes = new ArrayList<>();
        try {
            for (Part part : due) {
                InventoryWrite write = this.toWrite(player, slots, part.carrier());
                this.journal.write(write);
                slots.left(write);
                writes.add(write);
            }
            replaceAll(replacements);
        } catch (IOException | RuntimeException | LinkageError ex) {
            this.logger.log(Level.SEVERE, player + " keeps the items, could not change " + due, ex);
            return Outcome.FAILED;
        } finally {
            // Also after a failure: the player's file owns the items then, the rows only get a fresh copy
            writes.forEach(this.database);
        }
        for (Part part : due) part.carrier().setGroup(part.target());
        // Items and marks at once: a crash brings back either all from before or all from after the switch
        due.getFirst().carrier().saveFile();
        if (writes.stream().anyMatch(write -> write.group().equals(FirstGroup.UNKNOWN_GROUP))) {
            this.logger.warning("The last world of " + player + " is missing. The items from there are stored as world"
                    + " group " + FirstGroup.UNKNOWN_GROUP + " in the table group_inventories.");
        }
        return Outcome.SWITCHED;
    }

    private InventoryWrite toWrite(UUID player, PlayerSlots slots, Carrier carrier) throws IOException {
        String held = carrier.group();
        long base = slots.version(held);
        return new InventoryWrite(player, held, carrier.read(), base, Math.max(this.clock.getAsLong(), base + 1));
    }

    private static void replaceAll(List<Replacement> replacements) {
        List<Replacement> done = new ArrayList<>();
        try {
            for (Replacement replacement : replacements) {
                replacement.run();
                done.add(replacement);
            }
        } catch (RuntimeException | LinkageError ex) {
            done.forEach(Replacement::undo);
            throw ex;
        }
    }
}
