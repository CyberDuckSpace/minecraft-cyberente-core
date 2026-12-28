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
import de.datenente.cyberente.npc.NpcKind;
import de.datenente.cyberente.npc.NpcLook;
import de.datenente.cyberente.npc.Npcs;
import org.bukkit.entity.Player;

/** The NPC that opens the bank. */
final class BankNpc implements NpcKind {

    private final BankMenu bank;
    private final NpcLook look;

    BankNpc(BankMenu bank, Messages messages) {
        this.bank = bank;
        this.look = new NpcLook(messages.text("bank.npc.name"), messages.text("bank.npc.description"), null);
    }

    @Override
    public String id() {
        return Npcs.BANK_KIND;
    }

    @Override
    public NpcLook look(String target) {
        return this.look;
    }

    @Override
    public void click(Player player, String target) {
        this.bank.click(player);
    }
}
