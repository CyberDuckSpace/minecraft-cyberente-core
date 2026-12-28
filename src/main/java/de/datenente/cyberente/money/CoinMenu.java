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

import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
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
    private final MenuDialogs dialogs;
    private final Messages messages;

    CoinMenu(CoinDesk desk, MoneyService money, TaskScheduler scheduler, MenuDialogs dialogs, Messages messages) {
        this.desk = desk;
        this.money = money;
        this.scheduler = scheduler;
        this.dialogs = dialogs;
        this.messages = messages;
    }

    /** The way here behind the balance in the chat; Bedrock cannot click there. */
    Component hint(Player player) {
        boolean bedrock = BedrockPlayers.hasBedrockClient(player);
        return this.messages.text(bedrock ? "money.coin.hint.bedrock" : "money.coin.hint");
    }

    /** From any thread. */
    void open(Player player) {
        this.money.balance(player.getUniqueId()).whenComplete((balance, error) -> {
            if (error == null) this.scheduler.runOn(player, () -> this.show(player, balance), null);
            else this.messages.send(player, "common.database-unavailable");
        });
    }

    private void show(Player player, long balance) {
        List<ActionButton> buttons = new ArrayList<>();
        for (long amount : amounts(balance)) {
            buttons.add(this.dialogs.button(
                    Component.text(this.money.format(amount)),
                    Material.GOLD_NUGGET,
                    (clicker, view) -> this.desk.withdraw(clicker, amount)));
        }
        buttons.add(this.dialogs.button(
                this.messages.text("money.coin.other"), Material.NAME_TAG, (clicker, view) -> this.ask(clicker)));
        ActionButton close =
                this.dialogs.button(this.messages.text("menu.close"), Material.BARRIER, (clicker, view) -> {});
        List<DialogBody> body =
                List.of(DialogBody.plainMessage(this.messages.text("money.coin.info", this.money.formatBoth(balance))));
        this.dialogs.show(
                player, this.messages.text("money.coin.title"), body, List.of(), buttons, MenuDialogs.COLUMNS, close);
    }

    /** The usual amounts the player can pay. */
    static List<Long> amounts(long balance) {
        return LongStream.of(USUAL_AMOUNTS)
                .filter(amount -> amount <= balance)
                .boxed()
                .toList();
    }

    /** One button only: with more of them Bedrock makes a list to choose from. Closing it is a click, too. */
    private void ask(Player player) {
        DialogInput amount = DialogInput.text(AMOUNT, this.messages.text("bank.amount"))
                .width(MenuDialogs.INPUT_WIDTH)
                .maxLength(MAX_DIGITS)
                .build();
        ActionButton withdraw =
                this.dialogs.button(this.messages.text("money.coin.title"), Material.GOLD_NUGGET, this::typed);
        DialogBase base = DialogBase.builder(this.messages.text("money.coin.title"))
                .inputs(List.of(amount))
                .build();
        this.dialogs.showDialog(player, base, DialogType.notice(withdraw));
    }

    private void typed(Player player, DialogResponseView view) {
        String typed = view.getText(AMOUNT);
        if (typed == null || typed.isBlank()) return;
        this.withdraw(player, typed.strip());
    }

    /** @param text what the player typed */
    void withdraw(Player player, String text) {
        OptionalLong amount = Amounts.parse(text, 1);
        if (amount.isEmpty()) this.messages.send(player, "money.bad-amount", text);
        else this.desk.withdraw(player, amount.getAsLong());
    }
}
