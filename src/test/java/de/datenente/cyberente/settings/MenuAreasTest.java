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
package de.datenente.cyberente.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.menu.MenuArea;
import de.datenente.cyberente.menu.MenuIcon;
import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.preferences.SettingStore;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class MenuAreasTest {

    private static final MenuIcon ICON = MenuIcon.of(Material.STONE);
    private static final PluginTab CORE = new PluginTab("core", Component.text("Core"), ICON);
    private static final PluginTab SPACE = new PluginTab("space", Component.text("Space"), ICON);

    private final MenuAreas areas = new MenuAreas(mock(SettingStore.class));
    private final Player player = mock(Player.class);

    private static MenuArea area(String id) {
        return new MenuArea(id, Component.text(id), ICON);
    }

    @Test
    void everyPluginHasItsAreas() {
        this.areas.add(CORE, area("people"));
        this.areas.add(SPACE, area("missions"));
        this.areas.add(CORE, area("trade"));
        assertEquals(List.of(CORE, SPACE), this.areas.plugins(this.player));
        assertEquals(
                List.of("people", "trade"),
                this.areas.of(CORE, this.player).stream()
                        .map(entry -> entry.area().id())
                        .toList());
    }

    @Test
    void hiddenAreasAreOnlyForTheirPlayers() {
        MenuArea updates = this.areas.add(CORE, area("updates"), viewer -> viewer.hasPermission("update"));
        assertEquals(List.of(), this.areas.plugins(this.player));
        assertEquals(List.of(), this.areas.shownTo(this.player));
        assertEquals(List.of(updates), this.areas.all());
        when(this.player.hasPermission("update")).thenReturn(true);
        assertEquals(List.of(CORE), this.areas.plugins(this.player));
        assertEquals(1, this.areas.of(CORE, this.player).size());
    }

    @Test
    void anAreaIsThereOnce() {
        MenuArea trade = this.areas.add(CORE, area("trade"));
        assertThrows(IllegalArgumentException.class, () -> this.areas.add(SPACE, area("trade")));
        assertSame(trade, this.areas.share(SPACE, area("trade")));
        assertEquals(List.of(trade), this.areas.all());
    }

    @Test
    void onlyKnownAreasHaveSettings() {
        PlayerSetting setting = new PlayerSetting(
                Component.text("Tasten"),
                Material.LEVER,
                player -> Component.empty(),
                player -> true,
                (player, reopen) -> {});
        assertThrows(IllegalArgumentException.class, () -> this.areas.addSetting(area("vehicles"), setting));
        this.areas.addSetting(this.areas.add(SPACE, area("vehicles")), setting);
        assertEquals(List.of(setting), this.areas.find("vehicles").orElseThrow().settings());
    }
}
