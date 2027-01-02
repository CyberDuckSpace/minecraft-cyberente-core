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

import de.datenente.cyberente.adminmodes.AdminModes;
import de.datenente.cyberente.camera.CameraFlights;
import de.datenente.cyberente.commands.brigadier.BrigadierCommands;
import de.datenente.cyberente.configuration.MySQLConfig;
import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.features.SwitchBoard;
import de.datenente.cyberente.features.Switches;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.ScopeMoves;
import de.datenente.cyberente.inventories.GroupInventories;
import de.datenente.cyberente.inventories.GroupInventoryListener;
import de.datenente.cyberente.inventories.LockedItemsListener;
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.items.ExtraRegistry;
import de.datenente.cyberente.items.ItemListSender;
import de.datenente.cyberente.menu.BedrockForms;
import de.datenente.cyberente.menu.MenuArea;
import de.datenente.cyberente.menu.MenuIcon;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.menu.ModWindows;
import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.menu.SlotPictures;
import de.datenente.cyberente.messages.BedrockCoins;
import de.datenente.cyberente.messages.KnownCommands;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.messages.MovedTexts;
import de.datenente.cyberente.modes.PlayModes;
import de.datenente.cyberente.money.CoinItems;
import de.datenente.cyberente.money.MoneyModule;
import de.datenente.cyberente.money.MoneyScopes;
import de.datenente.cyberente.money.MoneyService;
import de.datenente.cyberente.names.NameModule;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.npc.Npcs;
import de.datenente.cyberente.party.Parties;
import de.datenente.cyberente.platform.AfkState;
import de.datenente.cyberente.platform.BedrockPacks;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ResourcePackPlayers;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.preferences.SettingStore;
import de.datenente.cyberente.preferences.SettingTable;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.root.FeaturesSubcommand;
import de.datenente.cyberente.root.GiveCommand;
import de.datenente.cyberente.root.ItemGiver;
import de.datenente.cyberente.root.RootCommand;
import de.datenente.cyberente.root.VersionSubcommand;
import de.datenente.cyberente.scheduler.PaperFoliaTaskScheduler;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.serverdata.DataKind;
import de.datenente.cyberente.serverdata.DataScopes;
import de.datenente.cyberente.settings.MenuAreas;
import de.datenente.cyberente.settings.PlayerSettings;
import de.datenente.cyberente.settings.SettingsCommand;
import de.datenente.cyberente.updater.UpdateNotifyListener;
import de.datenente.cyberente.updater.Updater;
import de.datenente.cyberente.updater.UpdaterModule;
import de.datenente.cyberente.updater.command.UpdateCommand;
import de.datenente.cyberente.updater.pack.ResourcePackListener;
import de.datenente.cyberente.utils.Shutdown;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import de.datenente.cyberente.whitelist.WhitelistModule;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;
import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Composition root of the core: what CyberEnte and CyberEnte-Space share (database, inventories, menus, texts,
 * updater). Both get the services over the getters, there is no static accessor.
 */
@Getter
public final class CyberEnteCore extends JavaPlugin {

    /** Texts of CyberEnte, which had those of the core before. */
    private static final String OLD_MESSAGES_FILE = "messages.json";

    /** Last key of the data of each table (ADR-074); not for editing. */
    private static final String SCOPES_FILE = "data-keys" + ".json";

    /** For the switches of the core and those of CyberEnte, and for {@code /core}. */
    public static final String FEATURES_PERMISSION = "cyberente.features";

    private static final String ROOT_NAME = "core";

    /** Kinds of worlds; other plugins add theirs. Also needed before {@link #onEnable()}. */
    private final WorldTypes worldTypes = WorldTypes.bundled();

    private final CriticalWork criticalWork = new CriticalWork();
    /** CyberEnte tells it who is AFK. */
    private final AfkState afkState = new AfkState();

    @Getter(AccessLevel.NONE)
    private CoreFolder folder;

    @Getter(AccessLevel.NONE)
    private @Nullable Shutdown shutdown;

    private ServerPlatform platform;
    private TaskScheduler taskScheduler;
    private Messages messages;
    private CoreConfig coreConfig;
    private MySQLConfig mySQLConfig;
    private WorldsConfig worldsConfig;
    private Databases databases;
    private BedrockPlayers bedrockPlayers;
    /** Which packs a Bedrock player has got from Geyser. */
    private final BedrockPacks bedrockPacks = new BedrockPacks();

    private ResourcePackPlayers resourcePackPlayers;
    /** Shows menus with the texts of the core. */
    private Menus menus;

    /** Shows players which special modes they are in; other plugins add theirs. */
    private AdminModes adminModes;

    /** The core in the menus all plugins share. */
    private PluginTab pluginTab;

    /** The areas of {@code /settings}; other plugins add theirs. */
    private MenuAreas menuAreas;

    /** What players choose for themselves, the same on all servers. */
    private SettingStore settingStore;

    /** Pictures in inventories with real items: what they are for and what belongs into a slot. */
    private SlotPictures slotPictures;

    /** What the core itself can switch on and off. */
    @Getter(AccessLevel.NONE)
    private Switches<CoreFeature> switches;

    /** The window with the switches of all plugins; they add theirs. */
    private SwitchBoard switchBoard;

    /** {@code /settings}; other plugins add their entries. */
    private PlayerSettings playerSettings;

    /** Those the core registers itself, without {@link #rootCommand}. */
    private List<Command> commands = List.of();

    /** {@code /give} with our items, for CyberEnte: it extends the one of Minecraft. */
    private Command giveCommand;

    private GroupInventories groupInventories;
    /** Parts of this server with inventories and money of their own; other plugins add theirs. */
    private PlayModes playModes;

    private ServerRestart serverRestart;
    private UpdaterModule updaterModule;
    private Network network;

    @Getter(AccessLevel.NONE)
    private @Nullable Parties parties;

    /** How the names of players look. */
    private PlayerNames playerNames;

    @Getter(AccessLevel.NONE)
    private @Nullable NameModule nameModule;

    /** NPCs of {@code /npc}; other plugins add what they can do. */
    private Npcs npcs;

    /** Flights of a camera, also those with a name of {@code /camera}. */
    private CameraFlights cameraFlights;

    /** {@code /core}. */
    private RootCommand rootCommand;

    private final ExtraItems extraItems = new ExtraItems();

    /** What {@code /summon} of CyberEnte makes appear; each gets the place and is called on its region. */
    private final ExtraRegistry<Consumer<Location>> summonables = new ExtraRegistry<>();

    @Getter(AccessLevel.NONE)
    private @Nullable MoneyModule moneyModule;

    @Getter(AccessLevel.NONE)
    private @Nullable WhitelistModule whitelistModule;

    // region Lifecycle
    @Override
    public void onEnable() {
        Logger logger = getLogger();
        new VersionCheck(logger).warn(getServer().getPluginManager().getPlugins());
        this.shutdown = new Shutdown(logger);
        this.folder = new CoreFolder(logger, getDataFolder().toPath());
        this.folder.takeOver();
        Path dataFolder = this.folder.path();
        this.platform = new ServerPlatform(logger);
        logger.info("Server-Type: " + this.platform.getName());
        this.taskScheduler = new PaperFoliaTaskScheduler(this);

        this.messages = new Messages(CyberEnteCore.class, logger, dataFolder, new BedrockCoins(this.bedrockPacks));
        this.messages.takeOver(this.folder.old().resolve(OLD_MESSAGES_FILE));
        MovedTexts.toCyberEnte(dataFolder, this.folder.old(), logger);
        this.messages.load();
        this.playModes = new PlayModes(logger, this.messages);
        this.coreConfig = new CoreConfig(logger, dataFolder, this.folder.old());
        this.switches = new Switches<>(CoreFeature.class, this.coreConfig);
        this.mySQLConfig = new MySQLConfig(logger, this.folder.databaseFile());

        DataScopes scopes = this.coreConfig.getDataScopes();
        this.databases = new Databases(
                logger,
                this.mySQLConfig,
                this.taskScheduler,
                scopes,
                new ScopeMoves(dataFolder.resolve(SCOPES_FILE), scopes, logger));
        this.shutdown.add("database", this.databases::close);
        this.databases.openDatabaseConnection();
        this.databases.startDatabaseConnectTask();

        this.bedrockPlayers = new BedrockPlayers(logger);
        this.resourcePackPlayers = new ResourcePackPlayers(this.bedrockPlayers);
        listen(this.resourcePackPlayers);
        this.menus = new Menus(this.taskScheduler, this.messages);
        this.switchBoard = new SwitchBoard(this.taskScheduler, this.menus, this.messages, logger);
        listen(Menus.chestClicks());
        new ModWindows(this, this.taskScheduler).start();
        this.adminModes = new AdminModes(this, this.taskScheduler, this.messages);
        listen(this.adminModes);
        this.shutdown.add("admin modes", this.adminModes::stop);
        BedrockForms forms =
                new BedrockForms(() -> this.switches.isOn(CoreFeature.BEDROCK_FORMS), this.bedrockPacks, dataFolder);
        // The first tick is after the start: nobody can join before, and Geyser is there
        this.taskScheduler.runGlobalLater(() -> forms.start(this), 1);
        this.switches.onChange(CoreFeature.BEDROCK_FORMS, on -> forms.warnWithoutPack(logger));
        this.slotPictures = new SlotPictures(this.taskScheduler);
        listen(this.slotPictures);
        this.pluginTab = new PluginTab("core", this.messages.text("plugin.core"), MenuIcon.of(Material.NETHER_STAR));
        this.settingStore = new SettingStore(
                logger,
                this.taskScheduler,
                new SettingTable(
                        this.databases.openShared(this.coreConfig.getSharedDatabase(), this, SettingTable.ENTITIES),
                        this.coreConfig.getDataScopes().key(DataKind.SETTINGS)));
        listen(this.settingStore);
        this.settingStore.start();
        this.shutdown.add("settings", this.settingStore::stop);
        this.menuAreas = new MenuAreas(this.settingStore);
        this.playerSettings =
                new PlayerSettings(this.taskScheduler, this.settingStore, this.menus, this.menuAreas, this.messages);

        this.serverRestart = new ServerRestart(
                logger,
                this.taskScheduler,
                this.messages,
                this.coreConfig.getRestartMode(),
                this.coreConfig.getRestartCountdownSeconds(),
                this.criticalWork);
        SpaceSwitch.takeOver(this.folder, logger);
        this.updaterModule = new UpdaterModule(
                this,
                getFile().toPath(),
                dataFolder,
                this.taskScheduler,
                this.messages,
                this.bedrockPlayers,
                this.serverRestart,
                this.criticalWork);
        this.updaterModule.start();
        listen(new UpdateNotifyListener(this.updaterModule));
        listen(new ResourcePackListener(
                this.updaterModule::sendResourcePack,
                this.updaterModule::offerResourcePack,
                this.taskScheduler,
                logger));
        listen(new ItemListSender(this, this.extraItems, this.resourcePackPlayers::hasPack));
        registerCommands();
        if (this.switches.isOn(CoreFeature.WHITELIST)) startWhitelist();
        this.playerNames = new PlayerNames(
                this.messages, this::isHidden, player -> getParties().flatMap(found -> found.of(player)));
        // The network comes later, but before the first world
        this.npcs =
                new Npcs(this, dataFolder, this.taskScheduler, this.messages, player -> this.network.isHidden(player));
        this.npcs.start();
        this.shutdown.add("npcs", this.npcs::stop);
        this.cameraFlights = new CameraFlights(this, dataFolder, this.taskScheduler, this.bedrockPlayers);
        this.cameraFlights.start();
        this.shutdown.add(
                "camera flights", () -> this.cameraFlights.stop(!this.platform.supportsWorldEntityIteration()));
        if (this.switches.isOn(CoreFeature.NPC)) this.npcs.startCommands(this.menus);
        if (this.coreConfig.isMoneyEnabled()) startMoney();

        this.network = new Network(
                this,
                this.coreConfig.getNetworkSettings(),
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.taskScheduler,
                this.messages,
                this.coreConfig.getNetworkSettings().enabled() ? getTravelMenus() : this.menus,
                this.bedrockPlayers,
                this.playerNames);
        this.network.onServers(this.coreConfig::rememberServers);
        this.network.start(this.npcs);
        this.shutdown.add("network", this.network::stop);
        if (this.switches.isOn(CoreFeature.PARTY)) startParties();
        if (this.switches.isOn(CoreFeature.NAMES)) startNames();
    }

    /** {@code /core}, {@code /update} and {@code /settings}; those of the other parts are for CyberEnte. */
    private void registerCommands() {
        this.rootCommand = new RootCommand(
                        ROOT_NAME,
                        List.of(),
                        FEATURES_PERMISSION,
                        this.messages.raw("command.core.description"),
                        this.pluginTab.name(),
                        this.messages)
                .add(new FeaturesSubcommand(
                        this.switchBoard.add(
                                this.pluginTab, FEATURES_PERMISSION, "/core features", this.switches, this.messages),
                        this.messages))
                .add(new VersionSubcommand(ROOT_NAME, FEATURES_PERMISSION, this.messages));
        this.commands = List.of(
                new UpdateCommand(this.updaterModule, this.messages, updateMenus()),
                new SettingsCommand(this.playerSettings, this.messages));
        this.giveCommand =
                new GiveCommand(new ItemGiver(this.extraItems, this.taskScheduler, this.messages), this.messages);
        List<Command> registered = new ArrayList<>(this.commands);
        registered.add(this.rootCommand);
        KnownCommands known = this.messages.getKnownCommands();
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            BrigadierCommands.register(event.registrar(), registered);
            // Those of other plugins come into the same tree
            known.read(event.registrar().getDispatcher().getRoot());
        });
    }

    /** Players of other servers never are: those do not tell about them. */
    private boolean isHidden(UUID player) {
        Player here = Bukkit.getPlayer(player);
        return here != null && this.network.isHidden(here);
    }

    private void startWhitelist() {
        this.whitelistModule = new WhitelistModule(
                this,
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.coreConfig.isWhitelistShared(),
                this.coreConfig.getServerName(),
                this.taskScheduler,
                this.messages,
                this.menus,
                this.bedrockPlayers);
        this.whitelistModule.start(this);
        this.shutdown.add("whitelist", this.whitelistModule::stop);
    }

    private void startMoney() {
        this.moneyModule = new MoneyModule(
                this,
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.coreConfig.getServerName(),
                new MoneyScopes(
                        this.coreConfig.getDataScopes().key(DataKind.WALLET),
                        this.coreConfig.getDataScopes().key(DataKind.BANK)),
                this.coreConfig.getMoneySettings(),
                this.switches.isOn(CoreFeature.COINS),
                this.taskScheduler,
                this.messages,
                areaMenus("trade", "settings.area.trade", Material.EMERALD),
                this.afkState,
                this.playerNames,
                this.playModes);
        this.moneyModule.start(this, this.databases, this.npcs, this.extraItems);
    }

    private void startParties() {
        this.parties = new Parties(
                this,
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.network,
                this.taskScheduler,
                this.messages,
                getPeopleMenus(),
                this.bedrockPlayers,
                this.playerNames,
                this.coreConfig.getDataScopes().key(DataKind.PARTY));
        this.parties.start();
        this.shutdown.add("parties", this.parties::stop);
    }

    /** For the menus of party and friends. */
    public Menus getPeopleMenus() {
        return areaMenus("people", "settings.area.people", Material.PLAYER_HEAD);
    }

    /** For the menus that lead somewhere: servers, homes, warps. */
    public Menus getTravelMenus() {
        return areaMenus("travel", "settings.area.travel", Material.COMPASS);
    }

    /** Only those who may use the updater see its area. */
    private Menus updateMenus() {
        MenuArea area =
                new MenuArea("updates", this.messages.text("settings.area.updates"), MenuIcon.of(Material.EMERALD));
        return this.menus.in(
                this.menuAreas.add(this.pluginTab, area, player -> player.hasPermission(Updater.PERMISSION)));
    }

    /** Menus the player can choose an own style for. */
    private Menus areaMenus(String id, String nameKey, Material icon) {
        MenuArea area = new MenuArea(id, this.messages.text(nameKey), MenuIcon.of(icon));
        return this.menus.in(this.menuAreas.share(this.pluginTab, area));
    }

    private void startNames() {
        this.nameModule = new NameModule(
                this.playerNames, this.platform, this.taskScheduler, this.settingStore, this.menus, this.messages);
        this.nameModule.start(this, this.playerSettings, this.parties != null);
        this.shutdown.add("names", this.nameModule::stop);
    }

    /** The commands the core has registered itself, for the help of CyberEnte; without {@code /core}. */
    public List<Command> getCommands() {
        List<Command> all = new ArrayList<>(this.commands);
        all.addAll(this.network.getCommands());
        return List.copyOf(all);
    }

    /**
     * The commands of the party, the money, the NPCs and the whitelist. In the game they belong to CyberEnte, which registers
     * them; the code is here, because Space uses the same.
     */
    public List<Command> getCyberEnteCommands() {
        List<Command> all = new ArrayList<>(this.npcs.getCommands());
        if (this.parties != null) all.addAll(this.parties.getCommands());
        if (this.moneyModule != null) all.addAll(this.moneyModule.getCommands());
        if (this.whitelistModule != null) all.add(this.whitelistModule.getCommand());
        return List.copyOf(all);
    }

    /** The money of the players; empty if it is switched off in {@code config.json}. */
    public Optional<MoneyService> getMoney() {
        return Optional.ofNullable(this.moneyModule).map(MoneyModule::getService);
    }

    /** Money as an item, for loot and rewards; empty if it or the money is switched off in {@code config.json}. */
    public Optional<CoinItems> getCoins() {
        return Optional.ofNullable(this.moneyModule).flatMap(MoneyModule::getCoins);
    }

    /** Parties of players on all servers; empty if they are switched off in {@code config.json}. */
    public Optional<Parties> getParties() {
        return Optional.ofNullable(this.parties);
    }

    /**
     * Own inventory per world group. CyberEnte calls it once its {@code config.json} is read: an old {@code storage.json}
     * has settings for both files and is renamed here.
     */
    public void startInventories() {
        if (this.groupInventories != null) throw new IllegalStateException("Inventories are already started");
        this.folder.takeOverWorlds();
        this.worldsConfig = new WorldsConfig(getLogger(), this.folder.path(), this.worldTypes);
        this.playModes.start(this.worldsConfig);
        this.groupInventories = new GroupInventories(
                getLogger(),
                this.folder.path(),
                this.databases,
                this.taskScheduler,
                this.worldsConfig,
                this.playModes,
                this.messages);
        listen(new GroupInventoryListener(this.groupInventories));
        listen(new LockedItemsListener(this.groupInventories));
        this.groupInventories.start();
        // Folia: players are on other threads, the last copy is at most a few minutes old
        if (!this.platform.supportsWorldEntityIteration()) return;
        this.shutdown.add("inventory copies", this.groupInventories::copyAll);
    }

    @Override
    public void onDisable() {
        // The first line of onEnable did not run
        if (this.shutdown == null) return;
        if (this.coreConfig != null && this.coreConfig.isEnabled(CoreFeature.WHITELIST) && !Bukkit.isStopping()) {
            this.shutdown.now("whitelist lock", () -> WhitelistModule.lockServer(getLogger()));
        }
        // Tasks first, so nothing touches state that is torn down below
        if (this.taskScheduler != null) this.shutdown.now("tasks", this.taskScheduler::shutdown);
        // Running update downloads are cancelled, nothing is moved into the update folder afterwards
        if (this.updaterModule != null) this.shutdown.now("updater", this.updaterModule::stop);
        this.shutdown.run();
    }

    private void listen(Listener listener) {
        getServer().getPluginManager().registerEvents(listener, this);
    }
    // endregion
}
