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

import de.datenente.cyberente.messages.Messages;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.bukkit.command.CommandSender;

/** Waits for the database and tells whoever has asked if there is no answer. */
final class AccountAnswers {

    private final AccountLookup accounts;
    private final Messages messages;

    AccountAnswers(AccountLookup accounts, Messages messages) {
        this.accounts = accounts;
        this.messages = messages;
    }

    /**
     * @param money of the mode whose account it is
     * @param then only if there is such a player
     */
    void find(CommandSender sender, MoneyService money, String name, Consumer<Account> then) {
        answer(
                sender,
                this.accounts.find(money, name),
                found -> found.ifPresentOrElse(then, () -> this.messages.send(sender, "stats.never-joined", name)));
    }

    <T> void answer(CommandSender sender, CompletableFuture<T> result, Consumer<T> then) {
        result.whenComplete((value, error) -> {
            if (error == null) then.accept(value);
            else this.messages.send(sender, "common.database-unavailable");
        });
    }
}
