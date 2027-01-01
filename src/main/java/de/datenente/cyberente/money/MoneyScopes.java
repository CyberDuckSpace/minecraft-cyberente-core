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

import de.datenente.cyberente.modes.PlayMode;

/**
 * Keys of the money of this server in the database (ADR-074).
 *
 * @param wallet key of the money on this server, with a bank
 * @param bank key of the bank, or of all money without a bank
 */
public record MoneyScopes(String wallet, String bank) {

    /** The keys of a mode; the main one has those from before there were modes. */
    MoneyScopes in(PlayMode mode) {
        return new MoneyScopes(this.wallet + mode.suffix(), this.bank + mode.suffix());
    }

    /** The bank, or all money if there is no bank. */
    Purse account() {
        return Purse.account(this.bank);
    }

    /** Where the money of this server is. */
    Purse purse(boolean withBank) {
        return withBank ? Purse.wallet(this.wallet) : this.account();
    }
}
