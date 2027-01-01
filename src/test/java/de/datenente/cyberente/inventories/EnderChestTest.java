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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.inventories.GroupSwitch.Outcome;
import de.datenente.cyberente.modes.PlayMode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every mode has its own ender chest. It changes together with the items or not at all, and is never lost or doubled. */
class EnderChestTest {

    private static final String MAIN = EnderChests.name(PlayMode.MAIN);
    private static final String LUCKY = EnderChests.name(FakeServer.LUCKY);

    @TempDir
    Path folder;

    private FakeServer server;
    private FakePlayer player;
    private FakePlayer chest;

    @BeforeEach
    void setUp() {
        this.server = new FakeServer(this.folder);
        this.player = this.server.player;
        this.chest = this.server.enderChest;
        this.player.carry("earth");
        this.chest.carry("treasure");
        this.player.saveFile();
    }

    private void assertHas(String items, String treasure) {
        assertEquals(items, this.player.items.contents());
        assertEquals(treasure, this.chest.items.contents());
    }

    @Test
    void everyModeHasItsOwn() throws IOException {
        this.server.joinLoaded("default");
        assertEquals(Outcome.SWITCHED, this.server.enter("lucky"));
        assertHas(FakePlayer.EMPTY, FakePlayer.EMPTY);
        // Both on the disk before anything reached the database
        assertEquals(2, this.server.files(InventoryJournal.FOLDER).size());

        this.player.carry("luck");
        this.chest.carry("lucky treasure");
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        assertHas("earth", "treasure");
        this.server.runJobs();
        assertEquals("lucky treasure", this.server.row(LUCKY));
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));

        assertEquals(Outcome.SWITCHED, this.server.enter("lucky"));
        assertHas("luck", "lucky treasure");
        this.server.runJobs();
        assertEquals("treasure", this.server.row(MAIN));
        assertEquals(List.of(), this.server.files(InventoryJournal.CONFLICT_FOLDER));
    }

    @Test
    void groupsOfAModeShareIt() {
        this.server.joinLoaded("default");
        this.server.enter("space");
        assertHas(FakePlayer.EMPTY, "treasure");
        this.server.enter("lucky");
        this.chest.carry("lucky treasure");
        this.server.enter("lucky_2");
        assertHas(FakePlayer.EMPTY, "lucky treasure");
        this.server.runJobs();
        assertEquals("treasure", this.server.row(MAIN));
    }

    /** The way back by a quit in one mode and a join in the other. */
    @Test
    void aRejoinInAnotherModeBringsTheRightOne() {
        this.server.joinLoaded("default");
        this.server.enter("lucky");
        this.chest.carry("lucky treasure");
        this.player.saveFile();

        // At once, nothing is in the database yet
        this.server.join("default", false);
        assertTrue(this.server.session.isLocked());
        this.server.runJobs();
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        assertHas("earth", "treasure");
        this.server.runJobs();
        assertEquals("lucky treasure", this.server.row(LUCKY));
    }

    @Test
    void aCrashRightAfterTheSwitchLosesNothing() {
        this.server.joinLoaded("default");
        this.server.enter("lucky");
        this.server.crash();

        this.server.joinLoaded("lucky");
        assertHas(FakePlayer.EMPTY, FakePlayer.EMPTY);
        this.server.enter("default");
        assertHas("earth", "treasure");
    }

    /** It is in the journal and still in the chest: what the player's file says counts. */
    @Test
    void aCrashBeforeThePlayerFileDoublesNothing() throws IOException {
        this.server.store.put(FakeServer.PLAYER, LUCKY, "lucky treasure", 5);
        this.server.journal.write(
                new InventoryWrite(FakeServer.PLAYER, MAIN, new GroupItems("treasure", 0, 0f), 0, 1000));
        this.server.crash();

        this.server.joinLoaded("default");
        assertHas("earth", "treasure");
        this.chest.carry("less treasure");
        this.server.enter("lucky");
        assertHas(FakePlayer.EMPTY, "lucky treasure");
        this.server.runJobs();
        assertEquals("less treasure", this.server.row(MAIN));
        this.server.enter("default");
        assertHas("earth", "less treasure");
    }

    @Test
    void withoutTheDatabaseNothingChanges() {
        new DatabaseMarker(this.folder).set();
        this.server.store.put(FakeServer.PLAYER, LUCKY, "lucky treasure", 5);
        this.server.store.down = true;
        this.server.joinLoaded("default");
        assertEquals(Outcome.WAITING, this.server.enter("lucky"));
        assertTrue(this.server.session.isLocked());
        assertHas("earth", "treasure");

        this.server.store.down = false;
        this.server.now += PlayerSession.RETRY_MILLIS;
        this.server.enter("lucky");
        this.server.runJobs();
        assertEquals(Outcome.SWITCHED, this.server.enter("lucky"));
        assertHas(FakePlayer.EMPTY, "lucky treasure");
        assertFalse(this.server.session.isLocked());
    }

    @Test
    void anUnreadableOneKeepsTheItemsToo() {
        this.server.store.put(FakeServer.PLAYER, LUCKY, FakePlayer.BROKEN, 5);
        this.server.joinLoaded("default");
        assertEquals(Outcome.UNREADABLE, this.server.enter("lucky"));
        assertHas("earth", "treasure");
        assertEquals(FakePlayer.BROKEN, this.server.row(LUCKY));
    }

    /** The chest comes first and has to go back. */
    @Test
    void ifTheItemsCannotBeReplacedTheChestComesBack() {
        this.server.store.put(FakeServer.PLAYER, LUCKY, "lucky treasure", 5);
        this.server.joinLoaded("default");
        this.player.replaceFails = true;
        assertEquals(Outcome.FAILED, this.server.enter("lucky"));
        assertHas("earth", "treasure");
        assertEquals(PlayMode.MAIN, this.server.session.enderChestMode());
        assertEquals("default", this.player.group);

        this.player.replaceFails = false;
        assertEquals(Outcome.SWITCHED, this.server.enter("lucky"));
        assertHas(FakePlayer.EMPTY, "lucky treasure");
        this.server.runJobs();
        assertEquals("treasure", this.server.row(MAIN));
    }

    @Test
    void ifOneCannotBeSavedBothStay() throws IOException {
        this.server.joinLoaded("default");
        this.player.readFails = true;
        assertEquals(Outcome.FAILED, this.server.enter("lucky"));
        assertHas("earth", "treasure");

        this.player.readFails = false;
        this.chest.carry("more treasure");
        assertEquals(Outcome.SWITCHED, this.server.enter("lucky"));
        this.server.runJobs();
        assertEquals("more treasure", this.server.row(MAIN));
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));
        assertEquals(List.of(), this.server.files(InventoryJournal.CONFLICT_FOLDER));
    }

    /** An admin puts the group into another mode: same items, another chest. */
    @Test
    void theChestChangesAloneIfTheGroupIsInAnotherMode() {
        this.player.group = "lucky";
        assertEquals(Outcome.SWITCHED, this.server.joinLoaded("lucky"));
        assertHas("earth", FakePlayer.EMPTY);
        this.server.runJobs();
        assertEquals("treasure", this.server.row(MAIN));
    }

    @Test
    void aServerWithoutDatabaseKeepsBoth() throws IOException {
        this.server.store.down = true;
        this.server.joinLoaded("default");
        this.server.enter("lucky");
        this.server.runJobs();
        this.chest.carry("lucky treasure");
        this.player.saveFile();

        this.server.joinLoaded("lucky");
        this.server.enter("default");
        assertHas("earth", "treasure");
        this.server.runJobs();
        this.server.enter("lucky");
        assertHas(FakePlayer.EMPTY, "lucky treasure");
        assertFalse(Files.exists(this.folder.resolve(DatabaseMarker.FILE_NAME)));
    }

    @Test
    void namesAreNoGroups() {
        Set<String> names = Set.of("default", FirstGroup.UNKNOWN_GROUP, MAIN, LUCKY);
        assertEquals(Set.of("default", FirstGroup.UNKNOWN_GROUP), EnderChests.groups(names));
        assertEquals(Set.of(PlayMode.MAIN, FakeServer.LUCKY), EnderChests.modes(names));
        // As in the rows from before there were modes
        assertEquals(InventoryEdit.CARRIED, EnderChests.toEdit(PlayMode.MAIN));
        assertEquals(MAIN, EnderChests.ofEdit(InventoryEdit.CARRIED));
        assertEquals(LUCKY, EnderChests.ofEdit(EnderChests.toEdit(FakeServer.LUCKY)));
    }
}
