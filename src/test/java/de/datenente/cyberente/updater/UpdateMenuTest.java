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
package de.datenente.cyberente.updater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuAnswers;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuPlace;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class UpdateMenuTest {

    private final Menus menus = mock(Menus.class);
    private final Player player = mock(Player.class);
    private final Messages messages = Messages.bundled(Logger.getLogger(UpdateMenuTest.class.getName()));

    private Menu shown() {
        ArgumentCaptor<Menu> menu = ArgumentCaptor.forClass(Menu.class);
        verify(this.menus, atLeastOnce()).show(eq(this.player), menu.capture());
        return menu.getValue();
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    @Test
    void theFirstTabOnlyHasWhatThereIsToDo() {
        UpdateStatus current = UpdateReportTest.status(UpdateCandidates.NONE);
        UpdateStatus update = UpdateReportTest.installable();
        List<UpdateStatus> all = List.of(current, update);
        assertEquals(List.of(update), UpdateMenu.Tab.UPDATES.of(all));
        assertEquals(all, UpdateMenu.Tab.ALL.of(all));
        assertEquals(Material.EMERALD, UpdateMenu.icon(update));
        assertEquals(Material.PAPER, UpdateMenu.icon(current));
    }

    @Test
    void aButtonNamesTheVersionsAndTheHintTheState() {
        UpdateOutput output = new UpdateOutput(null, this.messages, () -> false, viewer -> false);
        UpdateStatus update = UpdateReportTest.installable();
        assertEquals("Test 3.1.0 \u2192 3.2.0", plain(output.component(update.label(), false)));
        assertEquals("installierbar \u00B7 Test", plain(output.component(update.hint(), false)));
        UpdateStatus current = UpdateReportTest.status(UpdateCandidates.NONE);
        assertEquals("Test 3.1.0", plain(output.component(current.label(), false)));
    }

    @Test
    void notEverythingIsUpToDateWithAFailedCheckOrAPackThatDoesNotFit() {
        UpdateOutput output = new UpdateOutput(null, this.messages, () -> false, viewer -> false);
        UpdateStatus current = UpdateReportTest.status(UpdateCandidates.NONE);
        UpdateStatus pack = UpdateReportTest.packOfAnOlderMajor();
        List<UpdateStatus> all = List.of(current, current.failed(), pack);
        assertEquals(
                List.of("Test 5.9.0 passt nicht zu Core 6", "Prüfung fehlgeschlagen: Test (Server-Log)"),
                UpdateMenu.notes(UpdateMenu.Tab.UPDATES, all, false).stream()
                        .map(line -> plain(output.component(line, false)))
                        .toList());
        assertTrue(UpdateMenu.notes(UpdateMenu.Tab.ALL, all, false).isEmpty());
        assertEquals(Material.ORANGE_DYE, UpdateMenu.icon(pack));
        assertEquals(Material.ORANGE_DYE, UpdateMenu.icon(current.failed()));
        assertEquals(
                List.of(MessageLine.of("updater.menu.all-current")),
                UpdateMenu.notes(UpdateMenu.Tab.UPDATES, List.of(current), false));
        assertEquals(
                List.of(MessageLine.of("updater.menu.not-checked")),
                UpdateMenu.notes(UpdateMenu.Tab.ALL, List.of(), false));
        assertEquals(
                List.of(MessageLine.of("updater.status.no-targets")),
                UpdateMenu.notes(UpdateMenu.Tab.ALL, List.of(), true));
        // the console says the same, with the number of entries that are up to date
        assertEquals(
                "CyberEnte: 1 von 3 Einträgen aktuell [Liste]",
                plain(output.component(
                        UpdateReport.status(all, UpdateReportTest.PLAN).getFirst(), false)));
    }

    @Test
    void theDetailsInstallWithTheCommand() {
        EntryInfoMenu info = new EntryInfoMenu(this.menus, this.messages);
        info.show(this.player, EntryInfoViewTest.info(), back -> {});
        List<MenuEntry> buttons = this.shown().buttons();
        assertEquals(1, buttons.size(), "switches without the permission");
        assertEquals("5.2.0 installieren", plain(buttons.getFirst().label()));
        assertTrue(this.shown().back() != null, "no way back");
        buttons.getFirst().onClick().accept(this.player, MenuAnswers.NONE);
        verify(this.player).performCommand("update install viaversion");
        when(this.player.hasPermission(UpdaterModule.MANAGE_PERMISSION)).thenReturn(true);
        info.show(this.player, EntryInfoViewTest.info(), null);
        assertEquals(4, this.shown().buttons().size());
    }

    @Test
    void nothingIsShownWithoutThePermission() {
        UpdaterModule module = mock(UpdaterModule.class);
        new UpdateMenu(module, this.menus, this.messages).open(this.player, UpdateMenu.Tab.ALL, new MenuPlace());
        verify(this.menus, never()).show(any(), any());
    }
}
