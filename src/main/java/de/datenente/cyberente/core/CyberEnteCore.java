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

import de.datenente.cyberente.configuration.MySQLConfig;
import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.inventories.GroupInventories;
import de.datenente.cyberente.inventories.GroupInventoryListener;
import de.datenente.cyberente.inventories.LockedItemsListener;
import de.datenente.cyberente.invsee.InvseeCommand;
import de.datenente.cyberente.invsee.InvseeListener;
import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.money.MoneyModule;
import de.datenente.cyberente.money.MoneyService;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.platform.AfkState;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ResourcePackPlayers;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.scheduler.PaperFoliaTaskScheduler;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.updater.UpdaterModule;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.command.Command;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Composition root of the core: what CyberEnte and CyberEnte-Space share (database, inventories, menus, texts,
 * updater). Both get the services over the getters, there is no static accessor.
 */
@Getter
public final class CyberEnteCore extends JavaPlugin {

    /** All data stays in the folder of CyberEnte: the inventory journal and the settings were there before the core. */
    private static final String DATA_FOLDER = "CyberEnte";

    private static final String MESSAGES_FILE = "core-messages.json";

    /** Texts of CyberEnte, which had those of the core before. */
    private static final String OLD_MESSAGES_FILE = "messages.json";

    /** Kinds of worlds; other plugins add theirs. Also needed before {@link #onEnable()}. */
    private final WorldTypes worldTypes = WorldTypes.bundled();

    private final CriticalWork criticalWork = new CriticalWork();
    private final InvseeListener invseeListener = new InvseeListener();
    /** CyberEnte tells it who is AFK. */
    private final AfkState afkState = new AfkState();

    private Path sharedFolder;
    private ServerPlatform platform;
    private TaskScheduler taskScheduler;
    private Messages messages;
    private CoreConfig coreConfig;
    private MySQLConfig mySQLConfig;
    private WorldsConfig worldsConfig;
    private Databases databases;
    private BedrockPlayers bedrockPlayers;
    private ResourcePackPlayers resourcePackPlayers;
    private MenuDialogs menuDialogs;
    private GroupInventories groupInventories;
    private InvseeCommand invseeCommand;
    private ServerRestart serverRestart;
    private UpdaterModule updaterModule;
    private Network network;

    @Getter(AccessLevel.NONE)
    private @Nullable MoneyModule moneyModule;

    // region Lifecycle
    @Override
    public void onEnable() {
        Logger logger = getLogger();
        this.sharedFolder = getDataFolder().toPath().resolveSibling(DATA_FOLDER);
        this.platform = new ServerPlatform(logger);
        logger.info("Server-Type: " + this.platform.getName());
        this.taskScheduler = new PaperFoliaTaskScheduler(this);

        this.messages = new Messages(CyberEnteCore.class, logger, this.sharedFolder, MESSAGES_FILE);
        this.messages.takeOver(this.sharedFolder.resolve(OLD_MESSAGES_FILE));
        this.messages.load();
        this.coreConfig = new CoreConfig(logger, this.sharedFolder);
        this.mySQLConfig = new MySQLConfig(logger, this.sharedFolder);

        this.databases = new Databases(logger, this.mySQLConfig, this.taskScheduler);
        this.databases.openDatabaseConnection();
        this.databases.startDatabaseConnectTask();

        this.bedrockPlayers = new BedrockPlayers(logger);
        this.resourcePackPlayers = new ResourcePackPlayers(this.bedrockPlayers);
        listen(this.resourcePackPlayers);
        this.menuDialogs = new MenuDialogs(this.taskScheduler, this.messages);

        this.serverRestart = new ServerRestart(
                logger,
                this.taskScheduler,
                this.messages,
                this.coreConfig.getRestartMode(),
                this.coreConfig.getRestartCountdownSeconds(),
                this.criticalWork);
        this.updaterModule = new UpdaterModule(
                this,
                getFile().toPath(),
                this.sharedFolder,
                this.taskScheduler,
                this.messages,
                this.bedrockPlayers,
                this.serverRestart,
                this.criticalWork);
        this.updaterModule.start();
        if (this.coreConfig.isMoneyEnabled()) startMoney();

        this.network = new Network(
                this,
                this.coreConfig.getNetworkSettings(),
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.taskScheduler,
                this.messages,
                this.menuDialogs,
                this.bedrockPlayers);
        this.network.start();
    }

    private void startMoney() {
        this.moneyModule = new MoneyModule(
                this,
                this.databases,
                this.coreConfig.getSharedDatabase(),
                this.coreConfig.getServerName(),
                this.coreConfig.getMoneySettings(),
                this.taskScheduler,
                this.messages,
                this.menuDialogs,
                this.afkState);
        this.moneyModule.start(this, this.databases);
    }

    /** The commands the core has registered itself, for the help of CyberEnte. */
    public List<Command> getCommands() {
        List<Command> commands = new ArrayList<>(this.network.getCommands());
        if (this.moneyModule != null) commands.addAll(this.moneyModule.getCommands());
        return List.copyOf(commands);
    }

    /** The money of the players; empty if it is switched off in {@code core.json}. */
    public Optional<MoneyService> getMoney() {
        return Optional.ofNullable(this.moneyModule).map(MoneyModule::getService);
    }

    /**
     * Own inventory per world group and {@code /invsee}. CyberEnte calls it once its {@code config.json} is read: an old
     * {@code storage.json} has settings for both files and is renamed here. CyberEnte also registers the command, Paper
     * only allows that while a plugin is being enabled.
     */
    public void startInventories() {
        if (this.groupInventories != null) throw new IllegalStateException("Inventories are already started");
        this.worldsConfig = new WorldsConfig(getLogger(), this.sharedFolder, this.worldTypes);
        this.groupInventories = new GroupInventories(
                getLogger(), this.sharedFolder, this.databases, this.taskScheduler, this.worldsConfig, this.messages);
        listen(new GroupInventoryListener(this.groupInventories));
        listen(new LockedItemsListener(this.groupInventories));
        this.groupInventories.start();
        this.invseeCommand = new InvseeCommand(
                this.databases.getPlayerDatabase(), this.groupInventories.access(), this.taskScheduler, this.messages);
        listen(this.invseeListener);
    }

    @Override
    public void onDisable() {
        // Tasks first, so nothing touches state that is torn down below
        if (this.taskScheduler != null) safely("scheduler shutdown", this.taskScheduler::shutdown);
        // Running update downloads are cancelled, nothing is moved into the update folder afterwards
        if (this.updaterModule != null) safely("updater stop", this.updaterModule::stop);
        if (this.groupInventories != null && this.platform.supportsWorldEntityIteration()) {
            // Folia: players are on other threads, the last copy is at most a few minutes old
            safely("invsee stop", this.invseeListener::stop);
            safely("inventory copies", this.groupInventories::copyAll);
        }
        if (this.network != null) safely("network stop", this.network::stop);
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
