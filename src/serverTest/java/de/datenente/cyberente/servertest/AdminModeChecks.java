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

import de.datenente.cyberente.adminmodes.AdminMode;
import de.datenente.cyberente.adminmodes.ModeColor;
import de.datenente.cyberente.adminmodes.ModeSign;
import de.datenente.cyberente.core.CyberEnteCore;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.server.PluginDisableEvent;

/** The bar of the special modes, with real players. */
final class AdminModeChecks {

    private final CoreServerTest test;
    private final ModeSign vanish;
    private final ModeSign build;

    AdminModeChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.vanish = core.getAdminModes().add(test, new AdminMode(Component.text("Versteckt"), ModeColor.ADMIN));
        this.build = core.getAdminModes().add(core, new AdminMode(Component.text("Umbau"), ModeColor.BUILDING));
    }

    void run() {
        this.test.check("one bar shows all modes, only to the player", this::showsOneBar);
        this.test.check("the bar is gone after the player left", this::endsWithTheVisit);
        this.test.check("the bar is gone when its plugin stops", this::endsWithThePlugin);
    }

    /** The bars he sees, each with its colour. */
    private static List<String> bars(Player player) {
        List<String> bars = new ArrayList<>();
        for (BossBar bar : player.activeBossBars()) bars.add(FakePlayer.plain(bar.name()) + " " + bar.color());
        return bars;
    }

    private static void sees(Player player, String... bars) throws Exception {
        CoreServerTest.eventually(() -> bars(player).equals(List.of(bars)), List.of(bars) + " is not there");
    }

    private void showsOneBar() throws Exception {
        try (TestPlayer admin = TestPlayer.joined(this.test, "Admina");
                TestPlayer other = TestPlayer.joined(this.test, "Otto")) {
            this.build.show(admin.player(), true);
            sees(admin.player(), "Umbau YELLOW");
            this.vanish.show(admin.player(), true);
            sees(admin.player(), "Versteckt \u00B7 Umbau RED");
            sees(other.player());
            this.vanish.show(admin.player(), false);
            sees(admin.player(), "Umbau YELLOW");
            this.build.show(admin.player(), false);
            sees(admin.player());
        }
    }

    private void endsWithTheVisit() throws Exception {
        try (TestPlayer admin = TestPlayer.joined(this.test, "Admina")) {
            this.vanish.show(admin.player(), true);
            sees(admin.player(), "Versteckt RED");
            admin.quit();
            admin.join();
            this.build.show(admin.player(), true);
            sees(admin.player(), "Umbau YELLOW");
        }
    }

    private void endsWithThePlugin() throws Exception {
        try (TestPlayer admin = TestPlayer.joined(this.test, "Admina")) {
            this.build.show(admin.player(), true);
            this.vanish.show(admin.player(), true);
            sees(admin.player(), "Versteckt \u00B7 Umbau RED");
            this.test.onServer(() -> new PluginDisableEvent(this.test).callEvent());
            sees(admin.player(), "Umbau YELLOW");
        }
    }
}
