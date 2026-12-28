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
package de.datenente.cyberente.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.menu.MenuIcons.Viewer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class MenuIconsTest {

    @Test
    void itemsAndBlocks() {
        assertEquals("item/arrow", MenuIcons.sprite(Material.ARROW));
        assertEquals("block/grass_block_side", MenuIcons.sprite(Material.GRASS_BLOCK));
        assertNotNull(MenuIcons.picture(Material.SKELETON_SKULL));
    }

    @Test
    void bedrockGetsASymbol() {
        Component label = MenuIcons.label(MenuIcon.of(Material.CLOCK), Component.text("AFK"), Viewer.BEDROCK);
        assertEquals(
                Component.textOfChildren(Component.text("\u231A"), Component.space(), Component.text("AFK")), label);
    }

    @Test
    void ourItemsHaveTheirOwnPictures() {
        assertTrue(MenuIcons.hasOwn("suit_helmet"));
        assertTrue(MenuIcons.hasOwn("ship_scout_blue"));
        assertFalse(MenuIcons.hasOwn("from_a_newer_version"));
        assertFalse(MenuIcons.hasOwn(null));
    }
}
