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

import de.datenente.cyberente.core.CyberEnteCore;
import java.util.UUID;

/** The core without CyberEnte. */
public final class CoreServerTest extends ServerTestPlugin {

    @Override
    protected void checks() {
        CyberEnteCore core = getPlugin(CyberEnteCore.class);
        check("the core runs", () -> isEnabled("CyberEnte-Core"));
        check(
                "inventories start",
                () -> onServer(() -> {
                    core.startInventories();
                    return true;
                }));
        check("the updater is there", () -> isTrue(core.getUpdaterModule() != null, "no updater"));
        check("texts are there", () -> isTrue(core.getMessages() != null, "no texts"));
        if (DATABASE) {
            check("a player is saved", () -> savesPlayer(core));
            new NetworkChecks(this, core).run();
        } else {
            check("the network is off", () -> {
                isTrue(!core.getNetwork().isEnabled(), "network is on");
                isTrue(getServer().getCommandMap().getCommand("server") == null, "/server is there");
            });
        }
    }

    private static void savesPlayer(CyberEnteCore core) throws Exception {
        UUID id = UUID.randomUUID();
        await(core.getDatabases().getPlayerDatabase().createOrUpdate(id, "Test"));
        isTrue(await(core.getDatabases().getPlayerDatabase().getPlayer(id)).isPresent(), "player is missing");
    }
}
