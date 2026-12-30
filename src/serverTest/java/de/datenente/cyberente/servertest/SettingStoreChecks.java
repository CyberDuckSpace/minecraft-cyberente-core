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
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.preferences.Setting;
import de.datenente.cyberente.preferences.SettingStore;
import de.datenente.cyberente.preferences.SettingTable;
import de.datenente.cyberente.serverdata.DataKind;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.event.player.PlayerJoinEvent;

/** Settings of players on two servers with the same database. */
final class SettingStoreChecks {

    private static final Setting<String> COLOR = Setting.text("test_color", "white");

    private final CoreServerTest test;
    private final CyberEnteCore core;

    SettingStoreChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
    }

    void run() {
        this.test.check("a setting counts on the other server", this::isShared);
    }

    private SettingStore server() {
        PluginDatabase database = this.core.getDatabases().openShared("", this.test, SettingTable.ENTITIES);
        SettingStore store = new SettingStore(
                this.test.getLogger(),
                this.core.getTaskScheduler(),
                new SettingTable(
                        database, this.core.getCoreConfig().getDataScopes().key(DataKind.SETTINGS)));
        store.add(COLOR);
        return store;
    }

    private FakePlayer player(UUID id) {
        FakePlayer player = new FakePlayer(this.test);
        player.answer("getUniqueId", args -> id);
        player.answer("isConnected", args -> true);
        return player;
    }

    private void isShared() throws Exception {
        SettingStore first = server();
        SettingStore second = server();
        UUID id = UUID.randomUUID();
        FakePlayer here = player(id);
        FakePlayer there = player(id);

        change(() -> first.choose(here.player(), COLOR, "red=\u00E4"));
        arrives(second, there, "red=\u00E4");
        change(() -> second.reset(there.player(), COLOR));
        arrives(first, here, "white");
        first.stop();
        second.stop();
    }

    private void change(Runnable change) throws Exception {
        this.test.onServer(() -> {
            change.run();
            return true;
        });
    }

    /** Joins until the choice of the other server is saved. */
    private static void arrives(SettingStore store, FakePlayer player, String color) throws Exception {
        CoreServerTest.eventually(
                () -> {
                    store.onJoin(new PlayerJoinEvent(player.player(), Component.empty()));
                    return COLOR.of(player.player()).equals(color);
                },
                "not " + color);
    }
}
