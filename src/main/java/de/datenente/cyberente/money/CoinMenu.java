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
package de.datenente.cyberente.money;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuAnswers;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuInput;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.OptionalLong;
import java.util.stream.LongStream;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Picks how much money becomes an item: {@code /coins withdraw} without an amount. */
final class CoinMenu {

    private static final String AMOUNT = "amount";
    /** As long as {@link CoinItems#MAX_AMOUNT}. */
    private static final int MAX_DIGITS = 7;

    private static final long[] USUAL_AMOUNTS = {10, 50, 100, 250, 500, 1000};

    private final CoinDesk desk;
    private final MoneyService money;
    private final TaskScheduler scheduler;
    private final Menus menus;
    private final Messages messages;

    CoinMenu(CoinDesk desk, MoneyService money, TaskScheduler scheduler, Menus menus, Messages messages) {
        this.desk = desk;
        this.money = money;
        this.scheduler = scheduler;
        this.menus = menus;
        this.messages = messages;
    }

    /** The way here behind the balance in the chat; Bedrock cannot click there. */
    Component hint(Player player) {
        boolean bedrock = BedrockPlayers.hasBedrockClient(player);
        return this.messages.text(bedrock ? "money.coin.hint.bedrock" : "money.coin.hint");
    }

    /** With the money of the mode he is in. From any thread. */
    void open(Player player) {
        open(player, this.money.of(player));
    }

    /** @param money of the mode it is about, also if the player leaves it meanwhile */
    void open(Player player, MoneyService money) {
        money.balance(player.getUniqueId()).whenComplete((balance, error) -> {
            if (error == null) this.scheduler.runOn(player, () -> this.show(player, money, balance), null);
            else this.messages.send(player, "common.database-unavailable");
        });
    }

    private void show(Player player, MoneyService money, long balance) {
        Menu.Builder menu = Menu.list(this.messages.text("money.coin.title"))
                .text(this.messages.text("money.coin.info", this.money.formatBoth(balance)));
        for (long amount : amounts(balance)) {
            menu.button(MenuEntry.of(
                    Component.text(this.money.format(amount)),
                    Material.GOLD_NUGGET,
                    clicker -> this.desk.withdraw(clicker, money.mode(), amount)));
        }
        menu.button(MenuEntry.of(
                this.messages.text("money.coin.other"), Material.NAME_TAG, clicker -> ask(clicker, money)));
        this.menus.show(player, menu.build());
    }

    /** The usual amounts the player can pay. */
    static List<Long> amounts(long balance) {
        return LongStream.of(USUAL_AMOUNTS)
                .filter(amount -> amount <= balance)
                .boxed()
                .toList();
    }

    private void ask(Player player, MoneyService money) {
        Component title = this.messages.text("money.coin.title");
        MenuInput amount = new MenuInput.Text(AMOUNT, this.messages.text("bank.amount"), MAX_DIGITS);
        MenuEntry withdraw = MenuEntry.withAnswers(
                title, Material.GOLD_NUGGET, (clicker, answers) -> typed(clicker, money, answers));
        this.menus.show(player, Menu.page(title, List.of(), List.of(amount), withdraw));
    }

    private void typed(Player player, MoneyService money, MenuAnswers answers) {
        // Closing the page is a click, too
        answers.text(AMOUNT).filter(text -> !text.isBlank()).ifPresent(text -> withdraw(player, money, text.strip()));
    }

    /** From the mode he is in. @param text what the player typed */
    void withdraw(Player player, String text) {
        withdraw(player, this.money.of(player), text);
    }

    private void withdraw(Player player, MoneyService money, String text) {
        OptionalLong amount = Amounts.parse(text, 1);
        if (amount.isEmpty()) this.messages.send(player, "money.bad-amount", text);
        else this.desk.withdraw(player, money.mode(), amount.getAsLong());
    }
}
