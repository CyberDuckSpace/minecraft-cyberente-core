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

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.datenente.cyberente.modes.PlayMode;
import org.junit.jupiter.api.Test;

/** These keys are in the database of every server: another one would hide the money of everybody. */
class MoneyScopesTest {

    private static final PlayMode LUCKY = new PlayMode("lucky_block");

    private final MoneyScopes scopes = new MoneyScopes("server:one", "group:bank");

    @Test
    void theBankHasTheKeyFromBeforeTheModes() {
        assertEquals(new Purse("money_accounts", "group:bank"), this.scopes.account());
    }

    @Test
    void everyModeHasAPurseOfItsOwn() {
        assertEquals(new Purse("money_wallets", "server:one"), this.scopes.purse(PlayMode.MAIN, true));
        assertEquals(new Purse("money_wallets", "server:one/lucky_block"), this.scopes.purse(LUCKY, true));
    }

    @Test
    void withoutABankOnlyTheMoneyOfTheMainModeIsInTheAccount() {
        assertEquals(this.scopes.account(), this.scopes.purse(PlayMode.MAIN, false));
        // The same as with a bank: switching it on or off changes nothing there
        assertEquals(this.scopes.purse(LUCKY, true), this.scopes.purse(LUCKY, false));
    }
}
