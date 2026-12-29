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
import de.datenente.cyberente.features.SwitchStore;
import de.datenente.cyberente.money.MoneySettings;
import de.datenente.cyberente.network.NetworkSettings;
import de.datenente.cyberente.network.ServerAddress;
import de.datenente.cyberente.restart.Countdown;
import de.datenente.cyberente.restart.RestartMode;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * {@code plugins/CyberEnte-Core/config.json}: settings of the core. {@code restart} was in the {@code config.json} of CyberEnte
 * before and is taken from there once.
 */
public final class CoreConfig extends BoundedConfig<CoreObject> implements SwitchStore<CoreFeature> {

    static final String FILE_NAME = "config.json";

    /** Layout of the file. 1: first version. */
    static final int CONFIG_VERSION = 1;

    /** Where {@code restart} was before, in the folder of CyberEnte. */
    static final String OLD_FILE = "config.json";

    /** Prefix for log keys: a dotted literal would count as a message key (MessagesTest). */
    private static final String RESTART = "restart.";

    private static final String MONEY = "money.";

    static final String DEFAULT_CURRENCY = "Space Coins";
    private static final int MAX_CURRENCY_LENGTH = 32;
    private static final int MAX_TOP_LIMIT = 50;
    private static final int MAX_REWARD = 1_000_000;
    private static final int MAX_PLAYTIME_MINUTES = 24 * 60;

    private static final String NETWORK = "network.";

    private static final int MAX_PORT = 65535;

    private static final Pattern SERVER_NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    /** @param oldFolder that of CyberEnte */
    public CoreConfig(Logger logger, Path dataDirectory, Path oldFolder) {
        super(logger, dataDirectory, CoreObject.class, FILE_NAME);
        CoreObject config = this.getStorage();
        if (config == null || config.getConfigVersion() >= CONFIG_VERSION) return;
        takeRestart(config.getRestart(), oldFolder);
        config.setConfigVersion(CONFIG_VERSION);
        this.save();
    }

    @Override
    public void loadContent() {
        CoreObject config = this.getStorage();
        if (config == null) return;
        if (config.getRestart() == null) config.setRestart(new CoreObject.Restart());
        if (config.getNetwork() == null) config.setNetwork(new CoreObject.Network());
        if (config.getMoney() == null) config.setMoney(new CoreObject.Money());
        if (config.getNames() == null) config.setNames(new CoreObject.Switch());
        if (config.getParty() == null) config.setParty(new CoreObject.Switch());
        if (config.getNpc() == null) config.setNpc(new CoreObject.Switch());
        if (config.getCoins() == null) config.setCoins(new CoreObject.Switch());
        if (config.getBedrockForms() == null) config.setBedrockForms(new CoreObject.Switch());
        if (config.getWhitelist() == null) config.setWhitelist(new CoreObject.Whitelist());
        this.save();
    }

    private void takeRestart(CoreObject.Restart restart, Path oldFolder) {
        JsonObject old = JsonFiles.file(oldFolder.resolve(OLD_FILE), this.getPluginLogger())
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
        warnOnce(NETWORK + "server", String.valueOf(name), "is no name (a-z, 0-9, _ and -), using server");
        return "server";
    }

    public boolean isEnabled(CoreFeature feature) {
        return feature.in(this.getStorage()).isEnabled();
    }

    @Override
    public boolean isOn(CoreFeature feature) {
        return isEnabled(feature);
    }

    @Override
    public void set(CoreFeature feature, boolean on) {
        setEnabled(feature, on);
    }

    /** Saved at once, but only the next start of the server looks at it. */
    public synchronized void setEnabled(CoreFeature feature, boolean enabled) {
        feature.in(this.getStorage()).setEnabled(enabled);
        this.save();
    }

    // region Moved to CyberEnte
    /** Switches of features that are in CyberEnte now, by their id, as the admin left them; empty once it has taken them. */
    public Map<String, Boolean> movedSwitches() {
        CoreObject config = this.getStorage();
        Map<String, Boolean> moved = new HashMap<>();
        if (config.getFriends() != null)
            moved.put("friends", config.getFriends().isEnabled());
        if (config.getBlindness() != null)
            moved.put("blindness", config.getBlindness().isEnabled());
        return moved;
    }

    /** CyberEnte has saved the {@link #movedSwitches}. */
    public synchronized void forgetMovedSwitches() {
        this.getStorage().setFriends(null);
        this.getStorage().setBlindness(null);
        this.save();
    }
    // endregion

    /** Whether all servers of the shared database have one whitelist. */
    public boolean isWhitelistShared() {
        return this.getStorage().getWhitelist().isShared();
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
                bounded(MONEY + "playtimeMinutes", money.getPlaytimeMinutes(), 1, MAX_PLAYTIME_MINUTES),
                money.isBank(),
                bounded(MONEY + "topLimit", money.getTopLimit(), 1, MAX_TOP_LIMIT));
    }

    private String currency(String name) {
        if (name != null && !name.isBlank() && name.length() <= MAX_CURRENCY_LENGTH) return name.trim();
        warnOnce(MONEY + "currency", String.valueOf(name), "is no name, using " + DEFAULT_CURRENCY);
        return DEFAULT_CURRENCY;
    }

    /** {@code network}: the connection to the other servers. */
    public NetworkSettings getNetworkSettings() {
        CoreObject.Network network = this.getStorage().getNetwork();
        String host = host("host", network.getHost());
        String bedrockHost = host("bedrockHost", network.getBedrockHost());
        int port = bounded(NETWORK + "port", network.getPort(), 1, MAX_PORT);
        int bedrockPort = bounded(NETWORK + "bedrockPort", network.getBedrockPort(), 0, MAX_PORT);
        return new NetworkSettings(
                network.isEnabled(),
                getServerName(),
                new ServerAddress(host, port),
                new ServerAddress(bedrockHost.isEmpty() ? host : bedrockHost, bedrockPort),
                network.isChat(),
                network.isPlayerList(),
                network.isJoinMessages(),
                network.isSwitching(),
                network.isSwitchEffect());
    }

    /** A host without a port; {@code host:port} in one value is a common mistake, IPv6 has more colons. */
    private String host(String key, String value) {
        String host = value == null ? "" : value.trim();
        boolean withPort = host.indexOf(':') >= 0 && host.indexOf(':') == host.lastIndexOf(':');
        if (!withPort && host.chars().noneMatch(Character::isWhitespace)) return host;
        warnOnce(NETWORK + key, host, "is no host (the port has its own key), nobody can switch here");
        return "";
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
