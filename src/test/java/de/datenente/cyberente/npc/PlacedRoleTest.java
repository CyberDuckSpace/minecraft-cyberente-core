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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

import de.datenente.cyberente.messages.Messages;
import java.nio.file.Path;
import java.util.logging.Logger;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlacedRoleTest {

    private static final Logger LOGGER = Logger.getLogger(PlacedRoleTest.class.getName());

    @TempDir
    Path folder;

    private NpcsFile file;
    private PlacedRole role;

    @BeforeEach
    void setUp() {
        this.file = new NpcsFile(LOGGER, this.folder, Runnable::run);
        NpcKinds kinds = new NpcKinds();
        kinds.add(new FakeKind("warp", "farm"));
        this.role = new PlacedRole(this.file, kinds, player -> true, Messages.bundled(LOGGER));
        this.file.add("a", "warp", "farm", new NpcPlace("world", 0, 0, 0, 0));
    }

    private String name() {
        return PlainTextComponentSerializer.plainText()
                .serialize(this.role.look("a").name());
    }

    @Test
    void looksLikeItsKindUntilAnAdminChangesIt() {
        assertEquals("warp farm", name());
        assertEquals(Color.AQUA, this.role.look("a").color());

        this.file.change(
                "a",
                npc -> npc.withName("<gold>Hof</gold><click:run_command:'/op x'>")
                        .withSkin("alex"));
        assertEquals("Hof<click:run_command:'/op x'>", name(), "colors only");
        assertEquals(NpcSkin.ALEX, this.role.look("a").skin());
        assertNull(this.role.look("a").color(), "clothes would hide it");

        this.file.change("a", npc -> npc.withName(null).withSkin(null));
        assertEquals("warp farm", name());
        assertNull(this.role.look("a").skin());
    }

    @Test
    void staysWithoutItsPlugin() {
        this.file.change("a", npc -> npc.withKind("shop", ""));
        assertEquals("NPC", name());
        assertEquals(
                "NPC",
                PlainTextComponentSerializer.plainText()
                        .serialize(this.role.look("gone").name()));
    }

    @Test
    void doesNotGiveHiddenPlayersAway() {
        assertFalse(this.role.sees(mock(Player.class)));
    }
}
