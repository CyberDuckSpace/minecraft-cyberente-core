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

import static de.datenente.cyberente.servertest.CoreServerTest.eventually;
import static de.datenente.cyberente.servertest.CoreServerTest.isTrue;
import static de.datenente.cyberente.servertest.MoneyChecks.same;

import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.money.MoneyService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** The coin behind amounts of money: who gets it, and that everybody else still reads the name. */
final class CoinSymbolChecks {

    private static final String KEY = "cyberente.coin";
    private static final String FITTED = "Fitted ";

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final MoneyService money;

    CoinSymbolChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
        this.money = core.getMoney().orElseThrow();
    }

    void run() {
        this.test.check("the console and the log say the name of the money", this::isANameInTheLog);
        this.test.check("an item keeps the coin and the name", this::staysInAnItem);
        this.test.check("menus have the coin in every style", this::isInMenus);
        this.test.check("menus and messages fit their texts to who reads them", this::fitsTexts);
    }

    private void isANameInTheLog() throws Exception {
        this.test.onServer(() -> {
            this.core.getMessages().send(Bukkit.getConsoleSender(), "money.own", this.money.textBoth(7_654_321));
            return true;
        });
        eventually(
                () -> Files.readString(Path.of("logs/latest.log")).contains("7,6M Space Coins (7.654.321)"),
                "not in the log");
    }

    /** Through the format the server saves and sends items in. */
    private void staysInAnItem() {
        ItemStack item = ItemStack.of(Material.GOLD_NUGGET);
        item.editMeta(meta -> meta.displayName(this.money.text(1_234)));
        ItemStack read = ItemStack.deserializeBytes(item.serializeAsBytes());
        same("1.234 Space Coins", FakePlayer.plain(read.effectiveName()));
        isTrue(hasCoin(read.effectiveName()), json(read.effectiveName()));
    }

    private void isInMenus() throws Exception {
        for (MenuStyle style : MenuStyle.values()) {
            String shown = shown(this.core.getMenus(), style);
            isTrue(shown.contains(KEY) && shown.contains("Space Coins"), style + ": " + shown);
        }
    }

    /** As for Bedrock players with the pack; here it is another text, without Geyser nobody has one. */
    private void fitsTexts() throws Exception {
        Messages messages = new Messages(
                Messages.class,
                this.test.getLogger(),
                null,
                (player, text) -> Component.text(FITTED).append(text));
        messages.load();
        Menus menus = new Menus(this.core.getTaskScheduler(), messages);
        for (MenuStyle style : MenuStyle.values()) {
            String shown = shown(menus, style);
            // Text, button and hint; a chest does not tell its title
            isTrue(shown.split(FITTED, -1).length > 3, style + ": " + shown);
        }
        FakePlayer player = new FakePlayer(this.test);
        messages.send(player.player(), "money.own", this.money.text(5));
        same(true, player.lastMessage().startsWith(FITTED));
    }

    /** Everything a player sees of a menu. */
    private String shown(Menus menus, MenuStyle style) throws Exception {
        Menu menu = Menu.list(Component.text("Titel"))
                .text(Component.text("Info ").append(this.money.text(5)))
                .button(MenuEntry.of(Component.text("Knopf ").append(this.money.text(5)), Material.STONE, player -> {})
                        .withHint(Component.text("Tipp ").append(this.money.text(5))))
                .build();
        StringBuilder all = new StringBuilder();
        FakePlayer player = new FakePlayer(this.test);
        player.answer("showDialog", args -> all.append(MenuChecks.read(args[0])));
        player.answer("sendMessage", args -> all.append(json((Component) args[0])));
        this.test.onServer(() -> {
            style.save(player.player());
            menus.show(player.player(), menu);
            return true;
        });
        Inventory chest = player.openChest();
        if (chest == null) return all.toString();
        Stream.of(chest.getContents()).filter(Objects::nonNull).forEach(item -> {
            all.append(json(item.effectiveName()));
            List<Component> lore = item.lore();
            if (lore != null) lore.forEach(line -> all.append(json(line)));
        });
        return all.toString();
    }

    private static boolean hasCoin(Component text) {
        return json(text).contains(KEY);
    }

    private static String json(Component text) {
        return GsonComponentSerializer.gson().serialize(text);
    }
}
