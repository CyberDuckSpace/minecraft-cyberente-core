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

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuIcon;
import de.datenente.cyberente.menu.MenuInput;
import de.datenente.cyberente.menu.MenuPlace;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.menu.SlotPicture;
import de.datenente.cyberente.menu.SlotPictures;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.BannerPatternLayers;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** The same menus in all styles, with a player without a client. */
final class MenuChecks {

    /** The version of the messages both sides know now. */
    private static final String MOD = "cyberente:menu/1";

    private static final String MOD_ANSWERS = "cyberente:menu_answer/1";
    private static final Component TITLE = Component.text("Test");
    private static final List<Component> TEXTS = List.of(Component.text("Info"));

    private final CoreServerTest test;
    private final Menus menus;
    private final SlotPictures pictures;
    private final AtomicInteger clicks = new AtomicInteger();

    MenuChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.menus = core.getMenus();
        this.pictures = core.getSlotPictures();
    }

    void run() {
        this.test.check("a page is there in every style", this::showsPages);
        this.test.check("a question is there in every style", this::asks);
        this.test.check("menus take all inputs", this::takesInputs);
        this.test.check("a menu that stays open is a dialog of the game", this::staysOpen);
        this.test.check("on Bedrock it closes, because Geyser would show the old form again", this::closesOnBedrock);
        this.test.check("on Bedrock a long hint can be read, on Java nothing changes", this::showsLongHints);
        this.test.check("a long list has pages in every style", this::turnsPages);
        this.test.check("a list has tabs and marks what is chosen", this::marksTheChosen);
        this.test.check("a flag in a chest keeps its pattern", this::showsPatterns);
        this.test.check("a locked button does nothing", this::locks);
        this.test.check("the mod shows menus in its window", this::showsInTheMod);
        this.test.check("another version of the mod gets a dialog", this::keepsOtherMods);
        this.test.check("pictures of slots make room for items", this::showsSlotPictures);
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

    private void closesOnBedrock() throws Exception {
        Menu menu = Menu.list(TITLE).button(button("Schalter")).staysOpen().build();
        MoneyChecks.same("NONE", afterClick("vanilla", menu));
        MoneyChecks.same("CLOSE", afterClick("Geyser", menu));
    }

    /** In the text above the buttons, or behind a button of its own. */
    private void showsLongHints() throws Exception {
        String hint = "Ein langer Hinweis. ".repeat(6).trim();
        Menu.Builder menu = Menu.list(TITLE).button(button("Kurz").withHint(Component.text("Tipp")));
        menu.button(button("Eins").withHint(Component.text(hint)));
        String few = dialog("Geyser", menu.build(), "body");
        CoreServerTest.isTrue(few.contains("Eins") && few.contains(hint) && !few.contains("Tipp"), few);
        CoreServerTest.isTrue(!dialog("vanilla", menu.build(), "body").contains(hint), "on Java, too");

        menu.button(button("Zwei").withHint(Component.text(hint)));
        String many = dialog("Geyser", menu.build(), "body");
        CoreServerTest.isTrue(!many.contains(hint), many);
        CoreServerTest.isTrue(dialog("Geyser", menu.build()).contains("Erklärungen"), "no button for the hints");
        CoreServerTest.isTrue(!dialog("vanilla", menu.build()).contains("Erklärungen"), "the button is on Java, too");
    }

    /** What the client is told to do with the window after a click. */
    private String afterClick(String brand, Menu menu) throws Exception {
        return dialog(brand, menu, "afterAction");
    }

    /**
     * @param parts of what all dialogs have, from the outside to the inside; without any it is the whole dialog
     */
    private String dialog(String brand, Menu menu, String... parts) throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        player.joinWith(brand);
        AtomicReference<String> after = new AtomicReference<>("no dialog");
        player.answer("showDialog", args -> {
            after.set(read(args[0], parts));
            return null;
        });
        this.test.onServer(() -> {
            MenuStyle.DIALOG.save(player.player());
            this.menus.show(player.player(), menu);
            return true;
        });
        return after.get();
    }

    /** The API only builds dialogs, it does not say what is in them. */
    private static String read(Object dialog, String... parts) {
        Object found = dialog;
        try {
            found = found.getClass().getMethod("getHandle").invoke(found);
            if (parts.length > 0) found = found.getClass().getMethod("common").invoke(found);
            for (String part : parts) {
                found = found.getClass().getMethod(part).invoke(found);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        return found.toString();
    }

    private void turnsPages() throws Exception {
        Menu.Builder builder = Menu.list(TITLE).searchable();
        for (int i = 1; i <= 50; i++) builder.button(button("Nummer " + i + "."));
        Menu menu = builder.build();
        CoreServerTest.isTrue(show(MenuStyle.DIALOG, menu).dialogs() == 1, "no dialog");

        FakePlayer chest = show(MenuStyle.CHEST, builder.place(new MenuPlace()).build());
        CoreServerTest.isTrue(chest.chest().contains("Suchen"), "no search");
        CoreServerTest.isTrue(chest.chest().contains("Schließen"), "no way out");
        CoreServerTest.isTrue(!chest.chest().contains("Nummer 50."), "everything on one page");
        clickItem(chest, "Seite 2");
        CoreServerTest.eventually(() -> chest.chest().contains("Nummer 50."), "no second page");
        clickItem(chest, "Seite 1");
        CoreServerTest.eventually(() -> chest.chest().contains("Nummer 1."), "no way back");

        FakePlayer chat = show(MenuStyle.CHAT, builder.place(new MenuPlace()).build());
        chat.click(chat.line("Seite 2"));
        CoreServerTest.eventually(() -> chat.lastMessage().contains("Nummer 20."), "no second page in the chat");
    }

    private void marksTheChosen() throws Exception {
        Menu menu = Menu.list(TITLE)
                .tab(button("Reiter").withChosen(true))
                .button(button("Wahl").withChosen(true))
                .button(button("Andere"))
                .build();
        CoreServerTest.isTrue(show(MenuStyle.DIALOG, menu).dialogs() == 1, "no dialog");
        for (MenuStyle style : List.of(MenuStyle.CHEST, MenuStyle.CHAT)) {
            FakePlayer player = show(style, menu);
            String seen = player.chest() + player.lastMessage();
            CoreServerTest.isTrue(seen.contains("\u2714 Wahl") && seen.contains("\u2714 Reiter"), seen);
            CoreServerTest.isTrue(!seen.contains("\u2714 Andere"), seen);
        }
    }

    private void showsPatterns() throws Exception {
        ItemStack flag = ItemStack.of(Material.RED_BANNER);
        BannerPatternLayers layers = BannerPatternLayers.bannerPatternLayers()
                .add(new Pattern(DyeColor.WHITE, PatternType.CROSS))
                .build();
        flag.setData(DataComponentTypes.BANNER_PATTERNS, layers);
        Menu menu = Menu.list(TITLE)
                .button(MenuEntry.of(Component.text("Flagge"), MenuIcon.of(flag), player -> {}))
                .build();
        Inventory chest = show(MenuStyle.CHEST, menu).openChest();
        CoreServerTest.isTrue(chest != null, "no chest");
        ItemStack shown = null;
        for (ItemStack item : chest.getContents()) {
            if (item != null && item.getType() == Material.RED_BANNER) shown = item;
        }
        CoreServerTest.isTrue(shown != null, "no flag");
        CoreServerTest.isTrue(layers.equals(shown.getData(DataComponentTypes.BANNER_PATTERNS)), "pattern: " + shown);
    }

    private void locks() throws Exception {
        Menu menu = Menu.list(TITLE).button(button("Tor").withLocked(true)).build();
        int before = this.clicks.get();
        FakePlayer chest = show(MenuStyle.CHEST, menu);
        CoreServerTest.isTrue(chest.chest().contains("\u26BF Tor"), chest.chest());
        clickItem(chest, "Tor");
        TimeUnit.MILLISECONDS.sleep(500);
        CoreServerTest.isTrue(this.clicks.get() == before, "it worked");
        CoreServerTest.isTrue(chest.chest().contains("Tor"), "the menu is gone");
    }

    private FakePlayer withMod(String channel, Menu menu) throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        player.listenTo(channel);
        this.test.onServer(() -> {
            this.menus.show(player.player(), menu);
            return true;
        });
        return player;
    }

    private void showsInTheMod() throws Exception {
        ItemStack own = ItemStack.of(Material.PAPER);
        own.setData(DataComponentTypes.ITEM_MODEL, Key.key("cyberente:ufo"));
        Menu menu = Menu.list(TITLE)
                .button(button("Tor"))
                .button(MenuEntry.of(TITLE, MenuIcon.of(own), player -> {}))
                .build();
        FakePlayer player = withMod(MOD, menu);
        JsonObject open = JsonParser.parseString(player.modMessage()).getAsJsonObject();
        CoreServerTest.isTrue(
                player.dialogs() == 0 && open.get("type").getAsString().equals("open"), "" + open);
        JsonObject icon =
                open.getAsJsonArray("buttons").get(1).getAsJsonObject().getAsJsonObject("icon");
        ItemStack sent = ItemStack.deserializeBytes(
                Base64.getDecoder().decode(icon.get("data").getAsString()));
        CoreServerTest.isTrue(own.equals(sent), "another picture: " + sent);

        int before = this.clicks.get();
        String click = "{\"type\":\"click\",\"button\":0,\"menu\":" + open.get("menu") + "}";
        for (int i = 0; i < 2; i++) {
            this.test
                    .getServer()
                    .getMessenger()
                    .dispatchIncomingMessage(player.player(), MOD_ANSWERS, click.getBytes(StandardCharsets.UTF_8));
        }
        clicked(before);
        CoreServerTest.eventually(() -> player.modMessage().contains("close"), "the window is still open");
        CoreServerTest.isTrue(this.clicks.get() == before + 1, "worked twice");
    }

    private void keepsOtherMods() throws Exception {
        Menu menu = Menu.list(TITLE).button(button("Tor")).build();
        FakePlayer player = withMod("cyberente:menu/999", menu);
        CoreServerTest.isTrue(player.dialogs() == 1 && player.modMessage().isEmpty(), player.modMessage());
    }

    private void showsSlotPictures() throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        player.answer("getScheduler", args -> null);
        this.test.onServer(() -> {
            Inventory inventory = this.test.getServer().createInventory(null, 9, TITLE);
            this.pictures.open(
                    player.player(),
                    inventory,
                    List.of(
                            new SlotPicture.Info(8, TITLE, TEXTS),
                            new SlotPicture.Info(0, Component.text("Hilfe"), TEXTS)));
            CoreServerTest.isTrue(SlotPictures.isPicture(inventory.getItem(8)), "no i");
            CoreServerTest.isTrue(!SlotPictures.isPicture(inventory.getItem(1)), "a picture too many");
            player.clickItem("Hilfe");
            CoreServerTest.isTrue(SlotPictures.isPicture(inventory.getItem(0)), "the i is gone");
            return true;
        });
    }

    private void saysThatItIsEmpty() throws Exception {
        FakePlayer player = show(MenuStyle.CHEST, Menu.list(TITLE).build());
        CoreServerTest.isTrue(player.messages() == 1 && player.chest().isEmpty(), "no message");
    }
}
