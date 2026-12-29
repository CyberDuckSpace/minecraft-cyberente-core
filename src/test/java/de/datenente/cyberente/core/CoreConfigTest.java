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
package de.datenente.cyberente.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.money.MoneySettings;
import de.datenente.cyberente.network.NetworkSettings;
import de.datenente.cyberente.network.ServerAddress;
import de.datenente.cyberente.restart.RestartMode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoreConfigTest {

    private static final Logger LOGGER = Logger.getLogger(CoreConfigTest.class.getName());

    @Test
    void newServersGetTheDefaults(@TempDir Path folder) {
        CoreConfig config = new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"));
        assertEquals(RestartMode.STOP, config.getRestartMode());
        assertEquals(30, config.getRestartCountdownSeconds());
    }

    @Test
    void featuresAreOffUntilSwitchedOn(@TempDir Path folder) {
        CoreConfig config = new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"));
        for (CoreFeature feature : CoreFeature.values()) {
            assertFalse(config.isEnabled(feature), feature.id());
        }
        config.setEnabled(CoreFeature.PARTY, true);
        CoreConfig again = new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"));
        assertTrue(again.isEnabled(CoreFeature.PARTY));
        assertFalse(again.isEnabled(CoreFeature.NAMES));
    }

    @Test
    void switchesOfCyberEnteStayUntilItHasThem(@TempDir Path folder) throws IOException {
        Path cyberEnte = folder.resolveSibling("CyberEnte");
        assertTrue(new CoreConfig(LOGGER, folder, cyberEnte).movedSwitches().isEmpty(), "a new server has none");
        Files.writeString(
                folder.resolve(CoreConfig.FILE_NAME),
                "{\"configVersion\": 1, \"friends\": {\"enabled\": true}, \"blindness\": {\"enabled\": false}}");
        // The core may start more than once before CyberEnte is updated
        new CoreConfig(LOGGER, folder, cyberEnte);
        CoreConfig config = new CoreConfig(LOGGER, folder, cyberEnte);
        assertEquals(Map.of("friends", true, "blindness", false), config.movedSwitches());
        config.forgetMovedSwitches();
        assertTrue(new CoreConfig(LOGGER, folder, cyberEnte).movedSwitches().isEmpty());
        assertFalse(Files.readString(folder.resolve(CoreConfig.FILE_NAME)).contains("friends"));
    }

    @Test
    void theWhitelistIsSharedUnlessTheServerWantsItsOwn(@TempDir Path folder) throws IOException {
        assertTrue(new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte")).isWhitelistShared());
        Files.writeString(
                folder.resolve(CoreConfig.FILE_NAME),
                "{\"configVersion\": 1, \"whitelist\": {\"enabled\": true, \"shared\": false}}");
        CoreConfig config = new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"));
        assertTrue(config.isEnabled(CoreFeature.WHITELIST));
        assertFalse(config.isWhitelistShared());
    }

    @Test
    void restartIsTakenFromCyberEnteOnce(@TempDir Path plugins) throws IOException {
        Path own = Files.createDirectory(plugins.resolve("CyberEnte-Core"));
        Path cyberEnte = Files.createDirectory(plugins.resolve("CyberEnte"));
        Path old = cyberEnte.resolve(CoreConfig.OLD_FILE);
        Files.writeString(old, "{\"restart\": {\"mode\": \"auto\", \"countdownSeconds\": 90}}");
        assertEquals(RestartMode.AUTO, new CoreConfig(LOGGER, own, cyberEnte).getRestartMode());
        Files.writeString(old, "{\"restart\": {\"mode\": \"restart\"}}");
        CoreConfig again = new CoreConfig(LOGGER, own, cyberEnte);
        assertEquals(RestartMode.AUTO, again.getRestartMode());
        assertEquals(90, again.getRestartCountdownSeconds());
    }

    @Test
    void unusableValuesFallBack(@TempDir Path folder) throws IOException {
        Files.writeString(
                folder.resolve(CoreConfig.FILE_NAME),
                "{\"configVersion\": 1, \"restart\": {\"mode\": \"reboot\", \"countdownSeconds\": 0}}");
        CoreConfig config = new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"));
        assertEquals(RestartMode.STOP, config.getRestartMode());
        assertEquals(1, config.getRestartCountdownSeconds());
    }

    @Test
    void networkNeedsAUsableServerName(@TempDir Path folder) throws IOException {
        assertEquals("", new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte")).getSharedDatabase());
        Files.writeString(
                folder.resolve(CoreConfig.FILE_NAME),
                "{\"configVersion\": 1, \"network\": {\"database\": \" net \", \"server\": \"Mein Server\"}}");
        CoreConfig config = new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"));
        assertEquals("net", config.getSharedDatabase());
        assertEquals("server", config.getServerName());
    }

    @Test
    void moneyIsOnWithSmallAmounts(@TempDir Path folder) throws IOException {
        Files.writeString(folder.resolve(CoreConfig.FILE_NAME), "{\"configVersion\": 1}");
        CoreConfig config = new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"));
        assertTrue(config.isMoneyEnabled());
        assertEquals(new MoneySettings("Space Coins", 100, 10, 5, 30, false, 10), config.getMoneySettings());
        assertTrue(Files.readString(folder.resolve(CoreConfig.FILE_NAME)).contains("startingBalance"));
    }

    @Test
    void unusableMoneyValuesAreLimited(@TempDir Path folder) throws IOException {
        Files.writeString(
                folder.resolve(CoreConfig.FILE_NAME),
                "{\"configVersion\": 1, \"money\": {\"enabled\": false, \"currency\": \" \", \"startingBalance\": -5,"
                        + " \"dailyReward\": 0, \"playtimeReward\": 2000000, \"playtimeMinutes\": 0}}");
        CoreConfig config = new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"));
        assertFalse(config.isMoneyEnabled());
        assertEquals(new MoneySettings("Space Coins", 0, 0, 1_000_000, 1, false, 10), config.getMoneySettings());
    }

    private static NetworkSettings network(Path folder, String json) throws IOException {
        Files.writeString(folder.resolve(CoreConfig.FILE_NAME), "{\"configVersion\": 1, \"network\": {" + json + "}}");
        return new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte")).getNetworkSettings();
    }

    @Test
    void theNetworkIsOffAtFirst(@TempDir Path folder) {
        assertFalse(new CoreConfig(LOGGER, folder, folder.resolveSibling("CyberEnte"))
                .getNetworkSettings()
                .enabled());
    }

    @Test
    void bedrockUsesTheHostOfJavaIfItHasNone(@TempDir Path folder) throws IOException {
        NetworkSettings same = network(folder, "\"host\": \" play.example.org \", \"port\": 25566");
        assertEquals(new ServerAddress("play.example.org", 25566), same.java());
        assertEquals(new ServerAddress("play.example.org", 19132), same.bedrock());
        NetworkSettings own = network(folder, "\"host\": \"a.org\", \"bedrockHost\": \"b.org\", \"bedrockPort\": 0");
        assertEquals(new ServerAddress("b.org", 0), own.bedrock());
        assertFalse(own.bedrock().isSet());
    }

    @Test
    void aPortInTheHostIsNoAddress(@TempDir Path folder) throws IOException {
        assertFalse(network(folder, "\"host\": \"a.org:25566\"").java().isSet());
        assertTrue(network(folder, "\"host\": \"2001:db8::1\"").java().isSet());
    }
}
