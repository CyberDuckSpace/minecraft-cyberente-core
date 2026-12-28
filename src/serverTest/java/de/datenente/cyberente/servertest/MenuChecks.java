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
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuInput;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.Menus;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;

/** The same menus in all styles, with a player without a client. */
final class MenuChecks {

    private static final Component TITLE = Component.text("Test");
    private static final List<Component> TEXTS = List.of(Component.text("Info"));

    private final CoreServerTest test;
    private final Menus menus;
    private final AtomicInteger clicks = new AtomicInteger();

    MenuChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.menus = core.getMenuDialogs().menus();
    }

    void run() {
        this.test.check("a page is there in every style", this::showsPages);
        this.test.check("a question is there in every style", this::asks);
        this.test.check("menus take all inputs", this::takesInputs);
        this.test.check("a menu that stays open is a dialog of the game", this::staysOpen);
        this.test.check("a menu without buttons is a message", this::saysThatItIsEmpty);
    }

    private FakePlayer show(MenuStyle style, Menu menu) throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        this.test.onServer(() -> {
            style.save(player.player());
            this.menus.show(player.player(), menu);
            return true;
        });
        return player;
    }

    private MenuEntry button(String label) {
        return MenuEntry.of(Component.text(label), Material.STONE, player -> this.clicks.incrementAndGet());
    }

    private void clickItem(FakePlayer player, String name) throws Exception {
        this.test.onServer(() -> {
            player.clickItem(name);
            return true;
        });
    }

    private void clicked(int before) throws Exception {
        CoreServerTest.eventually(() -> this.clicks.get() == before + 1, "the click did nothing");
    }

    private void showsPages() throws Exception {
        Menu page = Menu.page(TITLE, TEXTS, List.of(), button("Weiter"));
        CoreServerTest.isTrue(show(MenuStyle.DIALOG, page).dialogs() == 1, "no dialog");

        int before = this.clicks.get();
        FakePlayer chest = show(MenuStyle.CHEST, page);
        clickItem(chest, "Weiter");
        clicked(before);

        FakePlayer chat = show(MenuStyle.CHAT, page);
        CoreServerTest.isTrue(chat.lastMessage().contains("Info"), chat.lastMessage());
        chat.click(chat.line("Weiter"));
        clicked(before + 1);
    }

    private void asks() throws Exception {
        Menu question = Menu.question(TITLE, TEXTS, button("Ja"), button("Nein"));
        CoreServerTest.isTrue(show(MenuStyle.DIALOG, question).dialogs() == 1, "no dialog");

        int before = this.clicks.get();
        FakePlayer chest = show(MenuStyle.CHEST, question);
        CoreServerTest.isTrue(chest.chest().contains("Nein"), chest.chest());
        clickItem(chest, "Ja");
        clicked(before);

        FakePlayer chat = show(MenuStyle.CHAT, question);
        chat.click(chat.line("Nein"));
        clicked(before + 1);
    }

    private void takesInputs() throws Exception {
        List<MenuInput.Option> options = List.of(
                new MenuInput.Option("small", Component.text("Klein")),
                new MenuInput.Option("big", Component.text("Groß")));
        Menu menu = Menu.list(TITLE)
                .input(new MenuInput.Text("name", TITLE, "zu lang", 3))
                .input(new MenuInput.Choice("size", TITLE, options, "big"))
                .input(new MenuInput.Range("amount", TITLE, 1, 64, 1, 1))
                .button(button("Ok"))
                .exit(this.menus.close())
                .build();
        for (MenuStyle style : MenuStyle.values()) {
            FakePlayer player = show(style, menu);
            CoreServerTest.isTrue(player.dialogs() == 1 && player.messages() == 0, "not a dialog for " + style);
        }
    }

    private void staysOpen() throws Exception {
        MenuEntry button = button("Schalter").withHint(Component.text("Tipp"));
        Menu menu = Menu.list(TITLE)
                .button(button)
                .oneColumn()
                .staysOpen()
                .exit(this.menus.close())
                .build();
        CoreServerTest.isTrue(show(MenuStyle.DIALOG, menu).dialogs() == 1, "no dialog");
        FakePlayer chat = show(MenuStyle.CHAT, menu);
        CoreServerTest.isTrue(!chat.lastMessage().contains("Schließen"), "something to close in the chat");
        CoreServerTest.isTrue(show(MenuStyle.CHEST, menu).chest().contains("Schließen"), "no way out of the chest");
    }

    private void saysThatItIsEmpty() throws Exception {
        FakePlayer player = show(MenuStyle.CHEST, Menu.list(TITLE).build());
        CoreServerTest.isTrue(player.messages() == 1 && player.chest().isEmpty(), "no message");
    }
}
