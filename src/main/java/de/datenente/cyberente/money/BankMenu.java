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
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** Moves money between this server and the bank: in a dialog, or directly for {@code /bank}. */
final class BankMenu {

    static final String PERMISSION = "cyberente.bank";

    private static final String AMOUNT = "amount";
    /** As long as {@link Amounts#MAX}. */
    private static final int MAX_DIGITS = 16;

    private final MoneyService money;
    private final TaskScheduler scheduler;
    private final MenuDialogs dialogs;
    private final HistoryCommand history;
    /** Null if money cannot become an item. */
    private final @Nullable CoinMenu coins;

    private final Messages messages;

    /** Direction of a move. */
    enum Move {
        DEPOSIT("bank.deposited", "bank.not-enough.wallet") {
            @Override
            CompletableFuture<Long> available(MoneyService money, UUID player) {
                return money.balance(player);
            }

            @Override
            CompletableFuture<Booking> book(MoneyService money, UUID player, long amount) {
                return money.toBank(player, amount);
            }
        },
        WITHDRAW("bank.withdrawn", "bank.not-enough.bank") {
            @Override
            CompletableFuture<Long> available(MoneyService money, UUID player) {
                return money.onBank(player);
            }

            @Override
            CompletableFuture<Booking> book(MoneyService money, UUID player, long amount) {
                return money.fromBank(player, amount);
            }
        };

        private final String doneKey;
        private final String notEnoughKey;

        Move(String doneKey, String notEnoughKey) {
            this.doneKey = doneKey;
            this.notEnoughKey = notEnoughKey;
        }

        /** What could be moved. */
        abstract CompletableFuture<Long> available(MoneyService money, UUID player);

        abstract CompletableFuture<Booking> book(MoneyService money, UUID player, long amount);
    }

    BankMenu(
            MoneyService money,
            TaskScheduler scheduler,
            MenuDialogs dialogs,
            HistoryCommand history,
            @Nullable CoinMenu coins,
            Messages messages) {
        this.money = money;
        this.scheduler = scheduler;
        this.dialogs = dialogs;
        this.history = history;
        this.coins = coins;
        this.messages = messages;
    }

    // region Dialog
    /** A click on an NPC. */
    void click(Player player) {
        if (!player.hasPermission(PERMISSION)) return;
        if (this.money.getSettings().bank()) open(player);
        else this.messages.send(player, "bank.off");
    }

    void open(Player player) {
        open(player, null);
    }

    /** @param result of the last move, on top */
    private void open(Player player, @Nullable Component result) {
        UUID id = player.getUniqueId();
        this.money
                .balance(id)
                .thenCombine(this.money.onBank(id), (here, bank) -> body(result, here, bank))
                .whenComplete((body, error) -> {
                    if (error == null) this.scheduler.runOn(player, () -> show(player, body), null);
                    else this.messages.send(player, "common.database-unavailable");
                });
    }

    private List<DialogBody> body(@Nullable Component result, long here, long bank) {
        List<DialogBody> body = new ArrayList<>();
        if (result != null) body.add(DialogBody.plainMessage(result));
        body.add(DialogBody.plainMessage(this.messages.text("bank.on-hand", this.money.formatBoth(here))));
        body.add(DialogBody.plainMessage(this.messages.text("bank.on-bank", this.money.formatBoth(bank))));
        return body;
    }

    private void show(Player player, List<DialogBody> body) {
        DialogInput amount = DialogInput.text(AMOUNT, this.messages.text("bank.amount"))
                .width(MenuDialogs.INPUT_WIDTH)
                .maxLength(MAX_DIGITS)
                .build();
        List<ActionButton> buttons = new ArrayList<>(List.of(
                typed("bank.deposit", Material.GOLD_NUGGET, Move.DEPOSIT),
                typed("bank.withdraw", Material.EMERALD, Move.WITHDRAW),
                all("bank.all.deposit", Material.GOLD_BLOCK, Move.DEPOSIT),
                all("bank.all.withdraw", Material.EMERALD_BLOCK, Move.WITHDRAW)));
        if (this.coins != null && player.hasPermission(CoinDesk.PERMISSION)) {
            buttons.add(this.dialogs.button(
                    this.messages.text("money.coin.title"),
                    Material.GOLD_NUGGET,
                    (clicker, view) -> this.coins.open(clicker)));
        }
        if (player.hasPermission(CoinsCommand.PERMISSION)) {
            buttons.add(this.dialogs.button(
                    this.messages.text("bank.history"),
                    Material.WRITABLE_BOOK,
                    (clicker, view) -> this.history.showOwn(clicker, 1)));
        }
        ActionButton close =
                this.dialogs.button(this.messages.text("menu.close"), Material.BARRIER, (clicker, view) -> {});
        this.dialogs.show(
                player, this.messages.text("bank.title"), body, List.of(amount), buttons, MenuDialogs.COLUMNS, close);
    }

    private ActionButton typed(String labelKey, Material icon, Move move) {
        return this.dialogs.button(this.messages.text(labelKey), icon, (clicker, view) -> move(clicker, move, view));
    }

    private void move(Player player, Move move, DialogResponseView view) {
        String typed = view.getText(AMOUNT);
        String text = typed == null ? "" : typed.strip();
        OptionalLong amount = Amounts.parse(text, 1);
        if (amount.isEmpty()) open(player, this.messages.text("money.bad-amount", text));
        else answerInDialog(player, book(player, move, amount.getAsLong()));
    }

    private ActionButton all(String labelKey, Material icon, Move move) {
        return this.dialogs.button(
                this.messages.text(labelKey), icon, (clicker, view) -> answerInDialog(clicker, bookAll(clicker, move)));
    }

    private void answerInDialog(Player player, CompletableFuture<Component> answer) {
        answer.whenComplete((text, error) -> {
            if (error == null) open(player, text);
            else this.messages.send(player, "common.database-unavailable");
        });
    }
    // endregion

    // region Moves
    /** @return what to tell the player */
    CompletableFuture<Component> book(Player player, Move move, long amount) {
        return move.book(this.money, player.getUniqueId(), amount).thenApply(booking -> switch (booking.status()) {
            case NOT_ENOUGH -> this.messages.text(move.notEnoughKey, this.money.formatBoth(booking.balance()));
            case ACCOUNT_FULL -> this.messages.text("bank.full");
            case BOOKED, ALREADY_BOOKED -> this.messages.text(move.doneKey, this.money.format(amount));
        });
    }

    /** Moves everything there is. */
    CompletableFuture<Component> bookAll(Player player, Move move) {
        return move.available(this.money, player.getUniqueId()).thenCompose(available -> {
            if (available > 0) return book(player, move, available);
            return CompletableFuture.completedFuture(this.messages.text(move.notEnoughKey, this.money.format(0)));
        });
    }
    // endregion
}
