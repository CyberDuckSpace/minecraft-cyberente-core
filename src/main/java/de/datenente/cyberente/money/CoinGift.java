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

import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.modes.PlayModes;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import java.util.stream.IntStream;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /give <player> cyberente:space_coin <worth> [amount]}: each item gets a number of its own. */
final class CoinGift implements ExtraItems.HandOut {

    static final String ID = "space_coin";

    private static final String WORTH = "wert";

    private final CoinItems coins;
    private final PlayModes modes;
    private final CoinStack stack;
    private final Logger logger;
    private final Messages messages;

    CoinGift(CoinItems coins, PlayModes modes, CoinStack stack, Logger logger, Messages messages) {
        this.coins = coins;
        this.modes = modes;
        this.stack = stack;
        this.logger = logger;
        this.messages = messages;
    }

    static List<ExtraItems.Choice> choices() {
        return List.of(ExtraItems.Choice.number(WORTH, 1, CoinItems.MAX_AMOUNT));
    }

    @Override
    public void give(CommandSender sender, Player target, Map<String, String> words, int amount) {
        String word = words.get(WORTH);
        if (word == null) {
            this.messages.send(sender, "money.coin.no-worth");
            return;
        }
        int worth = Integer.parseInt(word);
        this.logger.info(sender.getName() + ": " + amount + " coin items of " + worth + " for " + target.getName());
        String reason = "coin give by " + sender.getName();
        // For the inventory he has now, see CoinItems
        CoinItems coins = this.coins.in(this.modes.of(target));
        List<CompletableFuture<CoinItems.Outcome>> all = IntStream.range(0, amount)
                .mapToObj(item -> coins.give(target, worth, reason))
                .toList();
        CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).whenComplete((done, error) -> {
            if (error != null) {
                this.messages.send(sender, "common.database-unavailable");
                return;
            }
            if (!target.equals(sender)) {
                this.messages.send(sender, "give.given", amount, this.stack.name(worth), target.getName());
            }
            long onAccount = worth
                    * all.stream()
                            .filter(item -> item.join() == CoinItems.Outcome.ACCOUNT)
                            .count();
            if (onAccount < worth * (long) amount) {
                this.messages.send(target, "give.received", amount, this.stack.name(worth));
            }
            if (onAccount > 0) this.messages.send(target, "money.coin.returned", this.stack.name(onAccount));
        });
    }
}
