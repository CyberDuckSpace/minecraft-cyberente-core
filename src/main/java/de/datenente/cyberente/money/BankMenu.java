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
import de.datenente.cyberente.menu.MenuPlace;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** Moves money between the mode a player is in and the bank of all modes: in a dialog, or directly for {@code /bank}. */
final class BankMenu {

    static final String PERMISSION = "cyberente.bank";

    private static final String AMOUNT = "amount";
    /** As long as {@link Amounts#MAX}. */
    private static final int MAX_DIGITS = 16;

    private final MoneyService money;
    private final PlayModes modes;
    private final TaskScheduler scheduler;
    private final Menus menus;
    private final HistoryMenu history;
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
            PlayModes modes,
            TaskScheduler scheduler,
            Menus menus,
            HistoryMenu history,
            @Nullable CoinMenu coins,
            Messages messages) {
        this.money = money;
        this.modes = modes;
        this.scheduler = scheduler;
        this.menus = menus;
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

    /** Between the bank and the mode he is in. */
    void open(Player player) {
        open(player, this.money.of(player), null);
    }

    /**
     * @param money of the mode he opened it in, also if he leaves the mode while the menu is open
     * @param result of the last move, on top
     */
    private void open(Player player, MoneyService money, @Nullable Component result) {
        UUID id = player.getUniqueId();
        money.balance(id)
                .thenCombine(money.onBank(id), (here, bank) -> texts(money, result, here, bank))
                .whenComplete((texts, error) -> {
                    if (error == null) this.scheduler.runOn(player, () -> show(player, money, texts), null);
                    else this.messages.send(player, "common.database-unavailable");
                });
    }

    private List<Component> texts(MoneyService money, @Nullable Component result, long here, long bank) {
        List<Component> texts = new ArrayList<>();
        if (result != null) texts.add(result);
        texts.add(
                this.modes.isSplit()
                        ? this.messages.text("bank.on-hand-mode", money.formatBoth(here), this.modes.name(money.mode()))
                        : this.messages.text("bank.on-hand", money.formatBoth(here)));
        texts.add(this.messages.text("bank.on-bank", this.money.formatBoth(bank)));
        return texts;
    }

    private void show(Player player, MoneyService money, List<Component> texts) {
        Menu.Builder menu = Menu.list(this.messages.text("bank.title"))
                .input(new MenuInput.Text(AMOUNT, this.messages.text("bank.amount"), MAX_DIGITS))
                .button(typed(money, "bank.deposit", Material.GOLD_NUGGET, Move.DEPOSIT))
                .button(typed(money, "bank.withdraw", Material.EMERALD, Move.WITHDRAW))
                .button(all(money, "bank.all.deposit", Material.GOLD_BLOCK, Move.DEPOSIT))
                .button(all(money, "bank.all.withdraw", Material.EMERALD_BLOCK, Move.WITHDRAW));
        texts.forEach(menu::text);
        if (this.coins != null && player.hasPermission(CoinDesk.PERMISSION)) {
            menu.button(MenuEntry.of(
                    this.messages.text("money.coin.title"),
                    Material.GOLD_NUGGET,
                    clicker -> this.coins.open(clicker, money)));
        }
        if (player.hasPermission(CoinsCommand.PERMISSION)) {
            menu.button(MenuEntry.of(
                    this.messages.text("bank.history"),
                    Material.WRITABLE_BOOK,
                    clicker -> this.history.openOwn(clicker, new MenuPlace(), this::click)));
        }
        this.menus.show(player, menu.build());
    }

    private MenuEntry typed(MoneyService money, String labelKey, Material icon, Move move) {
        return MenuEntry.withAnswers(
                this.messages.text(labelKey), icon, (clicker, answers) -> move(clicker, money, move, answers));
    }

    private void move(Player player, MoneyService money, Move move, MenuAnswers answers) {
        String text = answers.text(AMOUNT).orElse("").strip();
        OptionalLong amount = Amounts.parse(text, 1);
        if (amount.isEmpty()) open(player, money, this.messages.text("money.bad-amount", text));
        else answerInDialog(player, money, book(player, money, move, amount.getAsLong()));
    }

    private MenuEntry all(MoneyService money, String labelKey, Material icon, Move move) {
        return MenuEntry.of(
                this.messages.text(labelKey),
                icon,
                clicker -> answerInDialog(clicker, money, bookAll(clicker, money, move)));
    }

    private void answerInDialog(Player player, MoneyService money, CompletableFuture<Component> answer) {
        answer.whenComplete((text, error) -> {
            if (error == null) open(player, money, text);
            else this.messages.send(player, "common.database-unavailable");
        });
    }
    // endregion

    // region Moves
    /** @return what to tell the player */
    CompletableFuture<Component> book(Player player, Move move, long amount) {
        return book(player, this.money.of(player), move, amount);
    }

    private CompletableFuture<Component> book(Player player, MoneyService money, Move move, long amount) {
        return move.book(money, player.getUniqueId(), amount).thenApply(booking -> switch (booking.status()) {
            case NOT_ENOUGH -> this.messages.text(move.notEnoughKey, this.money.formatBoth(booking.balance()));
            case ACCOUNT_FULL -> this.messages.text("bank.full");
            case BOOKED, ALREADY_BOOKED ->
                this.done(player, money, this.messages.text(move.doneKey, money.format(amount)));
        });
    }

    /** Says where the money is, if the player is in another mode by now. */
    private Component done(Player player, MoneyService money, Component text) {
        if (this.modes.of(player).equals(money.mode())) return text;
        return text.appendSpace().append(this.messages.text("money.of-mode", this.modes.name(money.mode())));
    }

    /** Moves everything there is. */
    CompletableFuture<Component> bookAll(Player player, Move move) {
        return bookAll(player, this.money.of(player), move);
    }

    private CompletableFuture<Component> bookAll(Player player, MoneyService money, Move move) {
        return move.available(money, player.getUniqueId()).thenCompose(available -> {
            if (available > 0) return book(player, money, move, available);
            return CompletableFuture.completedFuture(this.messages.text(move.notEnoughKey, this.money.format(0)));
        });
    }
    // endregion
}
