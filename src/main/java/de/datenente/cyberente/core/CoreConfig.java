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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.datenente.cyberente.configuration.BoundedConfig;
import de.datenente.cyberente.money.MoneySettings;
import de.datenente.cyberente.restart.Countdown;
import de.datenente.cyberente.restart.RestartMode;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.nio.file.Path;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * {@code plugins/CyberEnte/core.json}: settings of the core. {@code restart} was in the {@code config.json} of CyberEnte
 * before and is taken from there once.
 */
public final class CoreConfig extends BoundedConfig<CoreObject> {

    static final String FILE_NAME = "core.json";

    /** Layout of the file. 1: first version. */
    static final int CONFIG_VERSION = 1;

    /** Where {@code restart} was before. */
    static final String OLD_FILE = "config.json";

    /** Prefix for log keys: a dotted literal would count as a message key (MessagesTest). */
    private static final String RESTART = "restart.";

    private static final String MONEY = "money.";

    static final String DEFAULT_CURRENCY = "Space Coins";
    private static final int MAX_CURRENCY_LENGTH = 32;
    private static final int MAX_REWARD = 1_000_000;
    private static final int MAX_PLAYTIME_MINUTES = 24 * 60;

    private static final Pattern SERVER_NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    public CoreConfig(Logger logger, Path dataDirectory) {
        super(logger, dataDirectory, CoreObject.class, FILE_NAME);
    }

    @Override
    public void loadContent() {
        CoreObject config = this.getStorage();
        if (config == null) return;
        if (config.getRestart() == null) config.setRestart(new CoreObject.Restart());
        if (config.getNetwork() == null) config.setNetwork(new CoreObject.Network());
        if (config.getMoney() == null) config.setMoney(new CoreObject.Money());
        if (config.getConfigVersion() < CONFIG_VERSION) {
            takeRestart(config.getRestart());
            config.setConfigVersion(CONFIG_VERSION);
        }
        this.save();
    }

    private void takeRestart(CoreObject.Restart restart) {
        JsonObject old = JsonFiles.file(this.getDataDirectory().resolve(OLD_FILE), this.getPluginLogger())
                .map(json -> json.get("restart"))
                .filter(JsonElement::isJsonObject)
                .map(JsonElement::getAsJsonObject)
                .orElse(null);
        if (old == null) return;
        try {
            if (old.has("mode")) restart.setMode(old.get("mode").getAsString());
            if (old.has("countdownSeconds")) {
                restart.setCountdownSeconds(old.get("countdownSeconds").getAsInt());
            }
        } catch (RuntimeException ex) {
            this.getPluginLogger().warning("Unusable restart settings in " + OLD_FILE + ", check " + FILE_NAME);
        }
    }

    /** Name of the database all servers share; blank = the own one. */
    public String getSharedDatabase() {
        String database = this.getStorage().getNetwork().getDatabase();
        return database == null ? "" : database.trim();
    }

    /** Name of this server, for the other ones and {@code /server}. */
    public String getServerName() {
        String name = this.getStorage().getNetwork().getServer();
        if (name != null && SERVER_NAME.matcher(name).matches()) return name;
        warnOnce("network" + ".server", String.valueOf(name), "is no name (a-z, 0-9, _ and -), using server");
        return "server";
    }

    public boolean isMoneyEnabled() {
        return this.getStorage().getMoney().isEnabled();
    }

    public MoneySettings getMoneySettings() {
        CoreObject.Money money = this.getStorage().getMoney();
        return new MoneySettings(
                currency(money.getCurrency()),
                bounded(MONEY + "startingBalance", money.getStartingBalance(), 0, MAX_REWARD),
                bounded(MONEY + "dailyReward", money.getDailyReward(), 0, MAX_REWARD),
                bounded(MONEY + "playtimeReward", money.getPlaytimeReward(), 0, MAX_REWARD),
                bounded(MONEY + "playtimeMinutes", money.getPlaytimeMinutes(), 1, MAX_PLAYTIME_MINUTES));
    }

    private String currency(String name) {
        if (name != null && !name.isBlank() && name.length() <= MAX_CURRENCY_LENGTH) return name.trim();
        warnOnce(MONEY + "currency", String.valueOf(name), "is no name, using " + DEFAULT_CURRENCY);
        return DEFAULT_CURRENCY;
    }

    /** {@code restart.mode}; unknown values mean {@code stop} (logged). */
    public RestartMode getRestartMode() {
        String mode = this.getStorage().getRestart().getMode();
        if (mode == null) return RestartMode.STOP;
        return RestartMode.parse(mode).orElseGet(() -> {
            warnOnce(RESTART + "mode", mode, "is unknown, using stop");
            return RestartMode.STOP;
        });
    }

    public int getRestartCountdownSeconds() {
        return bounded(
                RESTART + "countdownSeconds",
                this.getStorage().getRestart().getCountdownSeconds(),
                Countdown.MIN_SECONDS,
                Countdown.MAX_SECONDS);
    }
}
