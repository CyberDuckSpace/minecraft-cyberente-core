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
import de.datenente.cyberente.network.NetworkServer;
import de.datenente.cyberente.network.NetworkSettings;
import de.datenente.cyberente.network.ServerAddress;
import de.datenente.cyberente.restart.Countdown;
import de.datenente.cyberente.restart.RestartMode;
import de.datenente.cyberente.serverdata.DataKind;
import de.datenente.cyberente.serverdata.DataScopes;
import de.datenente.cyberente.serverdata.KnownServer;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * {@code plugins/CyberEnte-Core/config.json}: settings of the core. {@code restart} was in the {@code config.json} of CyberEnte
 * before and is taken from there once.
 */
public final class CoreConfig extends BoundedConfig<CoreObject> implements SwitchStore<CoreFeature> {

    static final String FILE_NAME = "config.json";

    /** Layout of the file. 1: first version. 2: plain switches, this server in {@code network.server} (ADR-074). */
    static final int CONFIG_VERSION = 2;

    /** Id Space made for its storage before Core had one; taken over, its locks belong to it. */
    static final Path SPACE_SERVER_FILE = Path.of("..", "CyberEnte-Space", "storage-server" + ".txt");

    /** Where {@code restart} was before, in the folder of CyberEnte. */
    static final String OLD_FILE = "config.json";

    /** Prefix for log keys: a dotted literal would count as a message key (MessagesTest). */
    private static final String RESTART = "restart.";

    private static final String MONEY = "money.";

    private static final int MAX_CURRENCY_LENGTH = 32;
    private static final int MAX_TOP_LIMIT = 50;
    private static final int MAX_REWARD = 1_000_000;
    private static final int MAX_PLAYTIME_MINUTES = 24 * 60;

    private static final String NETWORK = "network.";

    private static final int MAX_PORT = 65535;

    private static final Pattern SERVER_NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    /** Problems in {@code sync} that are logged already. */
    private final Set<String> syncProblems = ConcurrentHashMap.newKeySet();

    /** @param oldFolder that of CyberEnte */
    public CoreConfig(Logger logger, Path dataDirectory, Path oldFolder) {
        super(logger, dataDirectory, CoreObject.class, FILE_NAME);
        CoreObject config = this.getStorage();
        if (config == null) return;
        boolean changed = false;
        if (config.getConfigVersion() < 1) takeRestart(config.getRestart(), oldFolder);
        if (config.getConfigVersion() < CONFIG_VERSION) {
            config.setConfigVersion(CONFIG_VERSION);
            changed = true;
        }
        CoreObject.Server server = config.getNetwork().getServer();
        if (!isId(server.getId())) {
            server.setId(firstId(dataDirectory));
            logger.info("This server has the id " + server.getId() + " now (network.server.id in " + FILE_NAME + ")");
            changed = true;
        }
        if (changed) this.save();
    }

    @Override
    protected JsonElement upgrade(JsonElement raw) {
        if (raw instanceof JsonObject config) CoreConfigUpgrade.toVersionTwo(config);
        return raw;
    }

    /** The id of the storage of Space, else a new one. */
    private String firstId(Path dataDirectory) {
        Path spaceFile = dataDirectory.resolve(SPACE_SERVER_FILE).normalize();
        try {
            if (Files.isRegularFile(spaceFile)) {
                String known = Files.readString(spaceFile).strip();
                if (isId(known)) return known;
            }
        } catch (IOException ex) {
            this.getPluginLogger().warning("Could not read " + spaceFile + ", making a new id");
        }
        return UUID.randomUUID().toString();
    }

    private static boolean isId(String id) {
        if (id == null || id.length() != 36) return false;
        try {
            return UUID.fromString(id).toString().equals(id.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    public void loadContent() {
        CoreObject config = this.getStorage();
        if (config == null) return;
        if (config.getRestart() == null) config.setRestart(new CoreObject.Restart());
        if (config.getNetwork() == null) config.setNetwork(new CoreObject.Network());
        if (config.getMoney() == null) config.setMoney(new CoreObject.Money());
        if (config.getWhitelist() == null) config.setWhitelist(new CoreObject.Switch());
        CoreObject.Network network = config.getNetwork();
        if (network.getServer() == null) network.setServer(new CoreObject.Server());
        if (network.getServers() == null) network.setServers(new ArrayList<>());
        CoreObject.Server server = network.getServer();
        if (server.getJava() == null) server.setJava(new CoreObject.JavaAddress());
        if (server.getBedrock() == null) server.setBedrock(new CoreObject.BedrockAddress());
        if (server.getFeatures() == null) server.setFeatures(new CoreObject.Features());
        if (server.getSync() == null) server.setSync(new LinkedHashMap<>());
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
        String name = this.getStorage().getNetwork().getServer().getName();
        if (name != null && SERVER_NAME.matcher(name).matches()) return name;
        warnOnce(serverKey("name"), String.valueOf(name), "is no name (a-z, 0-9, _ and -), using server");
        return "server";
    }

    public boolean isEnabled(CoreFeature feature) {
        return feature.isOn(this.getStorage());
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
        feature.set(this.getStorage(), enabled);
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

    /** Whether the whitelist is in a group of {@code sync}, so the servers of that group have one list. */
    public boolean isWhitelistShared() {
        return getDataScopes().isShared(DataKind.WHITELIST);
    }

    /** Id of this server, the key of its own data. */
    public String getServerId() {
        return this.getStorage().getNetwork().getServer().getId();
    }

    /**
     * Keeps {@code network.servers} as the network knows them, saved only if something changed.
     *
     * @param servers all servers of the network, this one too
     */
    public synchronized void rememberServers(List<NetworkServer> servers) {
        String own = getServerName();
        List<CoreObject.OtherServer> others = new ArrayList<>();
        for (NetworkServer server : servers) {
            if (server.name().equals(own)) continue;
            CoreObject.OtherServer other = new CoreObject.OtherServer();
            other.setName(server.name());
            other.setId(server.id());
            other.setSync(new LinkedHashMap<>(server.sync()));
            others.add(other);
        }
        CoreObject.Network network = this.getStorage().getNetwork();
        if (this.getGson().toJson(others).equals(this.getGson().toJson(network.getServers()))) return;
        network.setServers(others);
        this.save();
    }

    /** The other servers of the network with a valid id, as last seen; empty without network. */
    public List<KnownServer> getOtherServers() {
        List<CoreObject.OtherServer> others = this.getStorage().getNetwork().getServers();
        if (others == null) return List.of();
        return others.stream()
                .filter(other -> other.getName() != null && isId(other.getId()))
                .map(other -> new KnownServer(
                        other.getName(),
                        other.getId(),
                        DataScopes.of(other.getId(), other.getSync() == null ? Map.of() : other.getSync())))
                .toList();
    }

    /** Under which key each kind of data is saved; problems in {@code sync} are logged once. */
    public DataScopes getDataScopes() {
        CoreObject.Server server = this.getStorage().getNetwork().getServer();
        DataScopes scopes = DataScopes.of(server.getId(), server.getSync());
        for (String problem : scopes.problems()) {
            if (this.syncProblems.add(problem))
                this.getPluginLogger().warning(FILE_NAME + ": network.server.sync: " + problem);
        }
        return scopes;
    }

    public boolean isMoneyEnabled() {
        return this.getStorage().getMoney().isEnabled();
    }

    public MoneySettings getMoneySettings() {
        CoreObject.Money money = this.getStorage().getMoney();
        String currency = currency(money.getCurrency());
        return new MoneySettings(
                currency,
                money.getSymbol() == null ? MoneySettings.hasSymbol(currency) : money.getSymbol(),
                bounded(MONEY + "startingBalance", money.getStartingBalance(), 0, MAX_REWARD),
                bounded(MONEY + "dailyReward", money.getDailyReward(), 0, MAX_REWARD),
                bounded(MONEY + "playtimeReward", money.getPlaytimeReward(), 0, MAX_REWARD),
                bounded(MONEY + "playtimeMinutes", money.getPlaytimeMinutes(), 1, MAX_PLAYTIME_MINUTES),
                money.isBank(),
                bounded(MONEY + "topLimit", money.getTopLimit(), 1, MAX_TOP_LIMIT));
    }

    private String currency(String name) {
        if (name != null && !name.isBlank() && name.length() <= MAX_CURRENCY_LENGTH) return name.trim();
        warnOnce(MONEY + "currency", String.valueOf(name), "is no name, using " + MoneySettings.SPACE_COINS);
        return MoneySettings.SPACE_COINS;
    }

    /** {@code network}: the connection to the other servers. */
    public NetworkSettings getNetworkSettings() {
        CoreObject.Network network = this.getStorage().getNetwork();
        CoreObject.Server server = network.getServer();
        CoreObject.Features features = server.getFeatures();
        String host = host(serverKey("java", "host"), server.getJava().getHost());
        String bedrockHost =
                host(serverKey("bedrock", "host"), server.getBedrock().getHost());
        int port = bounded(serverKey("java", "port"), server.getJava().getPort(), 1, MAX_PORT);
        int bedrockPort =
                bounded(serverKey("bedrock", "port"), server.getBedrock().getPort(), 0, MAX_PORT);
        return new NetworkSettings(
                network.isEnabled(),
                getServerName(),
                server.getId(),
                Map.copyOf(server.getSync()),
                new ServerAddress(host, port),
                new ServerAddress(bedrockHost.isEmpty() ? host : bedrockHost, bedrockPort),
                features.isSharedChat(),
                features.isSharedPlayers(),
                features.isSharedJoins(),
                features.isSwitching(),
                features.isSwitchEffect());
    }

    /** {@code network.server.<parts>}, for the log. */
    private static String serverKey(String... parts) {
        return NETWORK + "server" + "." + String.join(".", parts);
    }

    /** A host without a port; {@code host:port} in one value is a common mistake, IPv6 has more colons. */
    private String host(String key, String value) {
        String host = value == null ? "" : value.trim();
        boolean withPort = host.indexOf(':') >= 0 && host.indexOf(':') == host.lastIndexOf(':');
        if (!withPort && host.chars().noneMatch(Character::isWhitespace)) return host;
        warnOnce(key, host, "is no host (the port has its own key), nobody can switch here");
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
