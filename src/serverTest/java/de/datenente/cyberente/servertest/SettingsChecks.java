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
import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuArea;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuIcon;
import de.datenente.cyberente.menu.MenuInput;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.ModStyle;
import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.settings.MenuAreas;
import de.datenente.cyberente.settings.PlayerSetting;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.Command;

/** {@code /settings} and menus in all styles, with a player without a client. */
final class SettingsChecks {

    private static final String MENUS = "Art der Menüs";

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final Command command;
    private final AtomicBoolean flag = new AtomicBoolean();

    SettingsChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
        this.command = core.getCommands().stream()
                .filter(command -> command.getName().equals("settings"))
                .findFirst()
                .orElseThrow();
    }

    void run() {
        this.test.check("/settings is there", () -> {
            for (String name : List.of("settings")) {
                CoreServerTest.isTrue(this.test.getServer().getCommandMap().getCommand(name) != null, "no /" + name);
            }
        });
        this.test.check("the settings change the style of menus", this::changesTheStyle);
        this.test.check("with our mod its window can be chosen, too", this::choosesTheMod);
        this.test.check("a line in the chat works once", this::clicksOnce);
        this.test.check("other plugins add settings", this::takesOtherSettings);
        this.test.check("an area has its own style and settings", this::changesAnArea);
        this.test.check("a menu with inputs stays a dialog", this::keepsInputs);
        this.test.check("Bedrock gets no menus in the chat", this::keepsBedrockOutOfTheChat);
    }

    private void execute(FakePlayer player, String... args) throws Exception {
        this.test.onServer(() -> this.command.execute(player.player(), "settings", args));
    }

    private void changesTheStyle() throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        execute(player);
        CoreServerTest.isTrue(player.dialogs() == 1, "no dialog");

        execute(player, "menu", "chat");
        CoreServerTest.isTrue(player.lastMessage().contains(MENUS + ": Chat"), player.lastMessage());
        player.click(player.line(MENUS));
        CoreServerTest.eventually(() -> player.lastMessage().contains("\u2714 Chat"), "no choice in the chat");
        player.click(player.line("Inventar"));
        CoreServerTest.eventually(() -> player.chest().contains(MENUS + ": Inventar"), "no settings in a chest");
        CoreServerTest.isTrue(MenuStyle.of(player.player()) == MenuStyle.CHEST, "not saved");

        this.test.onServer(() -> {
            player.clickItem(MENUS);
            return true;
        });
        CoreServerTest.eventually(() -> player.chest().contains("\u2714 Inventar"), "no choice in the chest");
        this.test.onServer(() -> {
            player.clickItem("Formular");
            return true;
        });
        CoreServerTest.eventually(() -> player.dialogs() == 2, "no settings in a dialog");
        CoreServerTest.isTrue(MenuStyle.of(player.player()) == MenuStyle.DIALOG, "not saved");

        int before = player.messages();
        execute(player, "menu", "window");
        CoreServerTest.isTrue(player.messages() == before + 1 && player.dialogs() == 2, "took a wrong style");
    }

    private void choosesTheMod() throws Exception {
        String window = PlainTextComponentSerializer.plainText().serialize(ModStyle.STYLE.name());
        FakePlayer player = new FakePlayer(this.test);
        player.listenTo("cyberente:menu/1");
        execute(player, "menu", "chat");
        player.click(player.line(MENUS));
        CoreServerTest.eventually(() -> player.lastMessage().contains("\u2714 Chat"), "no choice in the chat");
        CoreServerTest.isTrue(!player.lastMessage().contains("Standard"), player.lastMessage());
        player.click(player.line(window));
        CoreServerTest.eventually(() -> player.modMessage().contains("open"), "no settings in the window");
        CoreServerTest.isTrue(MenuStyle.standardOf(player.player()).equals(ModStyle.STYLE), "not saved");
    }

    private void clicksOnce() throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        execute(player, "menu", "chat");
        ClickEvent<?> line = player.line(MENUS);
        player.click(line);
        CoreServerTest.eventually(() -> player.lastMessage().contains("Zurück"), "no choice");
        int before = player.messages();
        player.click(line);
        TimeUnit.MILLISECONDS.sleep(500);
        CoreServerTest.isTrue(player.messages() == before, "worked twice");
        player.click(player.line("Zurück"));
        CoreServerTest.eventually(() -> player.lastMessage().contains(MENUS + ": Chat"), "no way back");
    }

    private void takesOtherSettings() throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        this.core
                .getPlayerSettings()
                .add(new PlayerSetting(
                        Component.text("Schalter"),
                        Material.LEVER,
                        viewer -> this.core.getMessages().text(this.flag.get() ? "common.on" : "common.off"),
                        viewer -> true,
                        (viewer, reopen) -> {
                            this.flag.set(!this.flag.get());
                            reopen.run();
                        }));
        this.core
                .getPlayerSettings()
                .add(new PlayerSetting(
                        Component.text("Geheim"),
                        Material.LEVER,
                        viewer -> Component.empty(),
                        viewer -> false,
                        (viewer, reopen) -> {}));
        execute(player, "menu", "chat");
        CoreServerTest.isTrue(player.lastMessage().contains("Schalter: aus"), player.lastMessage());
        CoreServerTest.isTrue(!player.lastMessage().contains("Geheim"), "shows a hidden setting");
        player.click(player.line("Schalter"));
        CoreServerTest.eventually(() -> player.lastMessage().contains("Schalter: an"), "not switched");
    }

    private void changesAnArea() throws Exception {
        MenuAreas areas = this.core.getMenuAreas();
        PluginTab plugin = new PluginTab("test", Component.text("Testplugin"), MenuIcon.of(Material.STONE));
        MenuArea area =
                areas.add(plugin, new MenuArea("test", Component.text("Prüfbereich"), MenuIcon.of(Material.STONE)));
        areas.addSetting(
                area,
                new PlayerSetting(
                        Component.text("Tasten"),
                        Material.LEVER,
                        viewer -> Component.text("eigene"),
                        viewer -> true,
                        (viewer, reopen) -> reopen.run()));

        FakePlayer player = new FakePlayer(this.test);
        execute(player, "menu", "chat");
        player.click(player.line("Einzelne Bereiche"));
        TimeUnit.MILLISECONDS.sleep(500);
        // Only with areas of the core there are tabs
        if (!player.lastMessage().contains("Prüfbereich")) player.click(player.line("Testplugin"));
        CoreServerTest.eventually(
                () -> player.lastMessage().contains("Prüfbereich: nicht eingestellt"), "no area in the list");
        player.click(player.line("Prüfbereich"));
        CoreServerTest.eventually(() -> player.lastMessage().contains("Tasten: eigene"), "no settings of the area");
        player.click(player.line("Inventar"));
        CoreServerTest.eventually(() -> player.lastMessage().contains("\u2714 Inventar"), "not chosen");
        CoreServerTest.isTrue(area.styleOf(player.player()) == MenuStyle.CHEST, "not saved");
        CoreServerTest.isTrue(MenuStyle.of(player.player()) == MenuStyle.CHAT, "changed the standard");
        player.click(player.line("Standard"));
        CoreServerTest.eventually(() -> area.chosen(player.player()).isEmpty(), "not back to the standard");
    }

    private void keepsInputs() throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        this.test.onServer(() -> {
            MenuStyle.CHAT.save(player.player());
            this.core
                    .getMenus()
                    .show(
                            player.player(),
                            Menu.list(Component.text("Test"))
                                    .input(new MenuInput.Text("name", Component.text("Name"), 20))
                                    .button(MenuEntry.of(Component.text("Ok"), Material.STONE, clicker -> {}))
                                    .build());
            return true;
        });
        CoreServerTest.isTrue(player.dialogs() == 1 && player.messages() == 0, "not a dialog");
    }

    private void keepsBedrockOutOfTheChat() throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        player.joinWith("Geyser");
        execute(player, "menu", "chat");
        CoreServerTest.isTrue(player.lastMessage().contains("Bedrock") && player.dialogs() == 0, player.lastMessage());
        // Chosen on Java with a linked account
        MenuStyle.CHAT.save(player.player());
        execute(player);
        CoreServerTest.isTrue(player.dialogs() == 1, "no form");
    }
}
