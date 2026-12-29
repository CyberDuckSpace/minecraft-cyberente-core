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

import de.datenente.cyberente.commands.brigadier.BrigadierCommands;
import de.datenente.cyberente.configuration.MySQLConfig;
import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.features.SwitchBoard;
import de.datenente.cyberente.features.Switches;
import de.datenente.cyberente.friends.Friends;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.inventories.GroupInventories;
import de.datenente.cyberente.inventories.GroupInventoryListener;
import de.datenente.cyberente.inventories.LockedItemsListener;
import de.datenente.cyberente.invsee.InvseeCommand;
import de.datenente.cyberente.invsee.InvseeListener;
import de.datenente.cyberente.items.ExtraItems;
import de.datenente.cyberente.items.ExtraRegistry;
import de.datenente.cyberente.items.ItemListSender;
import de.datenente.cyberente.menu.MenuArea;
import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.menu.MenuIcon;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.menu.SlotPictures;
import de.datenente.cyberente.menu.TextPage;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.money.CoinItems;
import de.datenente.cyberente.money.MoneyModule;
import de.datenente.cyberente.money.MoneyService;
import de.datenente.cyberente.names.NameModule;
import de.datenente.cyberente.names.PlayerNames;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.npc.Npcs;
import de.datenente.cyberente.party.Parties;
import de.datenente.cyberente.platform.AfkState;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ResourcePackPlayers;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.preferences.SettingStore;
import de.datenente.cyberente.preferences.SettingTable;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.root.RootCommand;
import de.datenente.cyberente.root.SwitchSubcommand;
import de.datenente.cyberente.scheduler.PaperFoliaTaskScheduler;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.settings.MenuAreas;
import de.datenente.cyberente.settings.PlayerSettings;
import de.datenente.cyberente.settings.SettingsCommand;
import de.datenente.cyberente.summon.SummonCommand;
import de.datenente.cyberente.travel.TravelBlindness;
import de.datenente.cyberente.updater.UpdateNotifyListener;
import de.datenente.cyberente.updater.UpdaterModule;
import de.datenente.cyberente.updater.pack.ResourcePackListener;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import de.datenente.cyberente.whitelist.WhitelistModule;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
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

    /** Kinds of worlds; other plugins add theirs. Also needed before {@link #onEnable()}. */
    private final WorldTypes worldTypes = WorldTypes.bundled();

    private final CriticalWork criticalWork = new CriticalWork();
    private final InvseeListener invseeListener = new InvseeListener();
    /** CyberEnte tells it who is AFK. */
    private final AfkState afkState = new AfkState();

    @Getter(AccessLevel.NONE)
    private CoreFolder folder;

    private ServerPlatform platform;
    private TaskScheduler taskScheduler;
    private Messages messages;
    private CoreConfig coreConfig;
    private MySQLConfig mySQLConfig;
    private WorldsConfig worldsConfig;
    private Databases databases;
    private BedrockPlayers bedrockPlayers;
    private ResourcePackPlayers resourcePackPlayers;
    /** Shows menus with the texts of the core. */
    private Menus menus;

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

    /** Only for plugins that do not use {@link #menus} yet. */
    private MenuDialogs menuDialogs;

    /** {@code /settings}; other plugins add their entries. */
    private PlayerSettings playerSettings;

    @Getter(AccessLevel.NONE)
    private Command settingsCommand;

    @Getter(AccessLevel.NONE)
    private Command summonCommand;

    private GroupInventories groupInventories;
    private InvseeCommand invseeCommand;
    private ServerRestart serverRestart;
    private UpdaterModule updaterModule;
    private Network network;

    @Getter(AccessLevel.NONE)
    private @Nullable Parties parties;

    @Getter(AccessLevel.NONE)
    private @Nullable Friends friends;

    /** How the names of players look. */
    private PlayerNames playerNames;

    @Getter(AccessLevel.NONE)
    private @Nullable NameModule nameModule;

    /** NPCs of {@code /npc}; other plugins add what they can do. */
    private Npcs npcs;

    private RootCommand rootCommand;
    private final ExtraItems extraItems = new ExtraItems();

    /** What {@code /summon} makes appear; each gets the place and is called on its region. */
    private final ExtraRegistry<Consumer<Location>> summonables = new ExtraRegistry<>();

    @Getter(AccessLevel.NONE)
    private @Nullable MoneyModule moneyModule;

    @Getter(AccessLevel.NONE)
    private @Nullable WhitelistModule whitelistModule;

    // region Lifecycle
    @Override
    public void onEnable() {
        Logger logger = getLogger();
        this.folder = new CoreFolder(logger, getDataFolder().toPath());
        this.folder.takeOver();
        Path dataFolder = this.folder.path();
        this.platform = new ServerPlatform(logger);
        logger.info("Server-Type: " + this.platform.getName());
        this.taskScheduler = new PaperFoliaTaskScheduler(this);

        this.messages = new Messages(CyberEnteCore.class, logger, dataFolder);
        this.messages.takeOver(this.folder.old().resolve(OLD_MESSAGES_FILE));
        this.messages.load();
        this.coreConfig = new CoreConfig(logger, dataFolder, this.folder.old());
        this.mySQLConfig = new MySQLConfig(logger, dataFolder);

        this.databases = new Databases(logger, this.mySQLConfig, this.taskScheduler);
        this.databases.openDatabaseConnection();
        this.databases.startDatabaseConnectTask();

        this.bedrockPlayers = new BedrockPlayers(logger);
        this.resourcePackPlayers = new ResourcePackPlayers(this.bedrockPlayers);
        listen(this.resourcePackPlayers);
        this.menuDialogs = new MenuDialogs(this.taskScheduler, this.messages);
        this.menus = this.menuDialogs.menus();
        listen(Menus.chestClicks());
        this.slotPictures = new SlotPictures(this.taskScheduler);
        listen(this.slotPictures);
        this.pluginTab = new PluginTab("core", this.messages.text("plugin.core"), MenuIcon.of(Material.NETHER_STAR));
        this.settingStore = new SettingStore(
                logger,
                this.taskScheduler,
                new SettingTable(
                        this.databases.openShared(this.coreConfig.getSharedDatabase(), this, SettingTable.ENTITIES)));
        listen(this.settingStore);
        this.settingStore.start();
        this.menuAreas = new MenuAreas(this.settingStore);
        this.playerSettings =
                new PlayerSettings(this.taskScheduler, this.settingStore, this.menus, this.menuAreas, this.messages);
        this.settingsCommand = new SettingsCommand(this.playerSettings, this.messages);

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
        this.summonCommand = new SummonCommand(this.summonables, this.taskScheduler, this.messages);
        this.rootCommand = new RootCommand(
                this.updaterModule,
                this.serverRestart,
                new TextPage(this.menus),
                this.bedrockPlayers,
                this.extraItems,
                this.taskScheduler,
                this.messages);
        this.rootCommand.add(new SwitchSubcommand(
                this.switchBoard.add(
                        this.pluginTab, SwitchSubcommand.PERMISSION, "/cyberente", this.switches, this.messages),
                this.messages));
        if (this.switches.isOn(CoreFeature.WHITELIST)) startWhitelist();
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            BrigadierCommands.register(
                    event.registrar(),
                    List.of(this.rootCommand, this.rootCommand.getUpdateCommand(), this.settingsCommand));
            for (Command command : extendedCommands()) BrigadierCommands.extend(event.registrar(), command);
        });
        this.playerNames = new PlayerNames(
                this.messages, this::isHidden, player -> getParties().flatMap(found -> found.of(player)));
        // The network comes later, but before the first world
        this.npcs =
                new Npcs(this, dataFolder, this.taskScheduler, this.messages, player -> this.network.isHidden(player));
        this.npcs.start();
        if (this.switches.isOn(CoreFeature.NPC)) this.npcs.startCommands();
        if (this.coreConfig.isMoneyEnabled()) startMoney();

        this.network = new Network(
                this,
                this.coreConfig.getNetworkSettings(),
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.taskScheduler,
                this.messages,
                this.coreConfig.getNetworkSettings().enabled()
                        ? areaMenus("travel", "settings.area.travel", Material.COMPASS)
                        : this.menus,
                this.bedrockPlayers,
                this.playerNames);
        this.network.start(this.npcs);
        if (this.switches.isOn(CoreFeature.PARTY)) startParties();
        if (this.switches.isOn(CoreFeature.FRIENDS)) startFriends();
        if (this.switches.isOn(CoreFeature.NAMES)) startNames();
        if (this.switches.isOn(CoreFeature.BLINDNESS)) startBlindness();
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
                this.bedrockPlayers);
        this.rootCommand.add(this.whitelistModule.start(this));
    }

    private void startMoney() {
        this.moneyModule = new MoneyModule(
                this,
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.coreConfig.getServerName(),
                this.coreConfig.getMoneySettings(),
                this.switches.isOn(CoreFeature.COINS),
                this.taskScheduler,
                this.messages,
                areaMenus("trade", "settings.area.trade", Material.EMERALD),
                this.afkState,
                this.playerNames);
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
                peopleMenus(),
                this.bedrockPlayers,
                this.playerNames);
        this.parties.start();
    }

    private void startFriends() {
        this.friends = new Friends(
                this,
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.network,
                this.taskScheduler,
                this.messages,
                peopleMenus(),
                this.playerSettings,
                this.bedrockPlayers,
                this.playerNames);
        this.friends.start();
    }

    /** Party and friends. */
    private Menus peopleMenus() {
        return areaMenus("people", "settings.area.people", Material.PLAYER_HEAD);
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
    }

    private void startBlindness() {
        TravelBlindness blindness = new TravelBlindness(this.messages);
        this.playerSettings.add(blindness.setting());
        listen(blindness);
    }

    /** Commands of Minecraft the core adds something to. */
    private List<Command> extendedCommands() {
        List<Command> commands = new ArrayList<>(this.rootCommand.getItemCommands());
        commands.add(this.summonCommand);
        return commands;
    }

    /** The commands the core has registered itself, for the help of CyberEnte; it has those of the root command already. */
    public List<Command> getCommands() {
        List<Command> commands = new ArrayList<>();
        commands.add(this.settingsCommand);
        commands.addAll(extendedCommands());
        commands.addAll(this.npcs.getCommands());
        commands.addAll(this.network.getCommands());
        if (this.parties != null) commands.addAll(this.parties.getCommands());
        if (this.friends != null) commands.addAll(this.friends.getCommands());
        if (this.moneyModule != null) commands.addAll(this.moneyModule.getCommands());
        return List.copyOf(commands);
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

    /** Friends of players on all servers; empty if they are switched off in {@code config.json}. */
    public Optional<Friends> getFriends() {
        return Optional.ofNullable(this.friends);
    }

    /**
     * Own inventory per world group and {@code /invsee}. CyberEnte calls it once its {@code config.json} is read: an old
     * {@code storage.json} has settings for both files and is renamed here. CyberEnte also registers the command, Paper
     * only allows that while a plugin is being enabled.
     */
    public void startInventories() {
        if (this.groupInventories != null) throw new IllegalStateException("Inventories are already started");
        this.folder.takeOverWorlds();
        this.worldsConfig = new WorldsConfig(getLogger(), this.folder.path(), this.worldTypes);
        this.groupInventories = new GroupInventories(
                getLogger(), this.folder.path(), this.databases, this.taskScheduler, this.worldsConfig, this.messages);
        listen(new GroupInventoryListener(this.groupInventories));
        listen(new LockedItemsListener(this.groupInventories));
        this.groupInventories.start();
        this.invseeCommand = new InvseeCommand(
                this.databases.getPlayerDatabase(), this.groupInventories.access(), this.taskScheduler, this.messages);
        listen(this.invseeListener);
    }

    /** The folder of CyberEnte, only for CyberEnte-Space up to 0.2.2. */
    public Path getSharedFolder() {
        return this.folder.old();
    }

    @Override
    public void onDisable() {
        if (this.coreConfig != null && this.coreConfig.isEnabled(CoreFeature.WHITELIST) && !Bukkit.isStopping()) {
            safely("whitelist lock", () -> WhitelistModule.lockServer(getLogger()));
        }
        // Tasks first, so nothing touches state that is torn down below
        if (this.taskScheduler != null) safely("scheduler shutdown", this.taskScheduler::shutdown);
        // Running update downloads are cancelled, nothing is moved into the update folder afterwards
        if (this.updaterModule != null) safely("updater stop", this.updaterModule::stop);
        if (this.groupInventories != null && this.platform.supportsWorldEntityIteration()) {
            // Folia: players are on other threads, the last copy is at most a few minutes old
            safely("invsee stop", this.invseeListener::stop);
            safely("inventory copies", this.groupInventories::copyAll);
        }
        if (this.nameModule != null) safely("names stop", this.nameModule::stop);
        if (this.parties != null) safely("parties stop", this.parties::stop);
        if (this.friends != null) safely("friends stop", this.friends::stop);
        if (this.network != null) safely("network stop", this.network::stop);
        if (this.whitelistModule != null) safely("whitelist stop", this.whitelistModule::stop);
        if (this.npcs != null) safely("npcs stop", this.npcs::stop);
        if (this.settingStore != null) safely("settings stop", this.settingStore::stop);
        if (this.databases != null) safely("database close", this.databases::close);
    }

    private void safely(String step, Runnable runnable) {
        try {
            runnable.run();
        } catch (RuntimeException ex) {
            getLogger().log(Level.WARNING, "Error during " + step + " on disable", ex);
        }
    }

    private void listen(Listener listener) {
        getServer().getPluginManager().registerEvents(listener, this);
    }
    // endregion
}
