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

import de.datenente.cyberente.commands.brigadier.BrigadierCommands;
import de.datenente.cyberente.core.CoreFeature;
import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.hibernate.ScopeMoves;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.hibernate.database.PlayerStats;
import de.datenente.cyberente.hibernate.mappings.SQLPlayer;
import de.datenente.cyberente.hibernate.mappings.SQLPlayerStats;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.serverdata.DataScopes;
import de.datenente.cyberente.updater.signature.ReleaseSignatures;
import de.datenente.cyberente.updater.signature.SignatureStatus;
import de.datenente.cyberente.utils.serialization.NbtInventory;
import de.datenente.cyberente.utils.worlds.CustomWorldCreator;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.GameRule;
import org.bukkit.GameRules;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.ShulkerBox;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

/** The core without CyberEnte. */
public final class CoreServerTest extends ServerTestPlugin {

    @Override
    public void onEnable() {
        getPlugin(CyberEnteCore.class).getExtraItems().addPlain("test", () -> true, () -> ItemStack.of(Material.STONE));
        registerCommandsOfCyberEnte(getPlugin(CyberEnteCore.class));
        super.onEnable();
    }

    @Override
    protected void checks() {
        CyberEnteCore core = getPlugin(CyberEnteCore.class);
        check("the core runs", () -> isEnabled("CyberEnte-Core"));
        check("the core warns about plugins that do not fit", CoreServerTest::warnsAboutOldVersions);
        OpenEditChecks openEdits = new OpenEditChecks(this, core);
        if (DATABASE) openEdits.prepare();
        check(
                "inventories start",
                () -> onServer(() -> {
                    core.startInventories();
                    return true;
                }));
        if (DATABASE) openEdits.run();
        check("the updater is there", () -> isTrue(core.getUpdaterModule() != null, "no updater"));
        for (String line : List.of(
                "core",
                "core features",
                "core version",
                "update",
                "update help",
                "update list 1",
                "update info cyberente-core")) {
            check("/" + line + " works without CyberEnte", () -> command(line));
        }
        check("the updater checks signatures", CoreServerTest::checksSignatures);
        check("features are listed and switched", () -> switchesFeatures(core));
        check("the window switches features", () -> switchesInTheWindow(core));
        check("/item is only that of Minecraft", () -> {
            List<String> words = suggestions("item ");
            isTrue(words == null || !words.contains("cyberente:test"), "only " + words);
        });
        check(
                "/give has our items and those of Minecraft",
                () -> suggests("give @a ", "cyberente:test", "minecraft:diamond"));
        check("/give works", () -> isTrue(command("give @a cyberente:test 2"), "it does not know our item"));
        check("the files are in the own folder", CoreServerTest::hasMoved);
        check("texts are there", () -> isTrue(core.getMessages() != null, "no texts"));
        check("items of the NBT API are read", CoreServerTest::readsOldItems);
        check("money is on", () -> isTrue(core.getMoney().isPresent(), "no money"));
        if (core.getPlatform().supportsWorldManagement()) {
            check("our worlds have no patrols and traders", this::startsWorldsWithoutVisitors);
        } else {
            skip("our worlds have no patrols and traders", "Folia cannot create or unload worlds");
        }
        new SettingsChecks(this, core).run();
        new MenuChecks(this, core).run();
        new CommandTextChecks(this, core).run();
        new AdminModeChecks(this, core).run();
        new PackChecks(this, core).run();
        new CoinSymbolChecks(this, core).run();
        new NameChecks(this, core).run();
        new NpcChecks(this, core).run();
        new EnderChestChecks(this, core).run();
        new GroupInventoryChecks(this, core).run();
        if (!DATABASE) {
            check("money without a database", () -> MoneyChecks.failsWithoutDatabase(core));
            check("money as an item without a database", () -> CoinChecks.failsWithoutDatabase(this, core));
            check("the history without a database", () -> HistoryChecks.failsWithoutDatabase(this, core));
            check("parties without a database", () -> PartyChecks.failsWithoutDatabase(core));
            check("whitelist: without a database only OPs get in", () -> WhitelistChecks.failsWithoutDatabase(this));
            check("the network is off", () -> {
                isTrue(!core.getNetwork().isEnabled(), "network is on");
                isTrue(getServer().getCommandMap().getCommand("server") == null, "/server is there");
            });
            return;
        }
        check("a player is saved", () -> savesPlayer(core));
        check("playtime and deaths count per server, with the sum of all", () -> countsStatsPerServer(core));
        check("a new group gets only the rows it is missing", () -> copiesIntoANewGroup(core));
        MoneyChecks money = new MoneyChecks(core);
        check("a booking changes balance and log", money::books);
        check("nobody gets below 0 or above the limit", money::keepsTheLimits);
        check("a key books once", money::booksAKeyOnce);
        check("a key books once with two servers at once", money::booksAKeyOnceOnTwoServers);
        check("parallel transfers of two servers keep the sum", money::keepsTheSum);
        check("parallel withdrawals never give more than there is", money::withdrawsOnlyWhatIsThere);
        check("starting balance and daily reward come once", money::greetsOnce);
        check("names, top list and set", money::findsAndSets);
        check("the bank connects the money of two servers", money::theBankConnectsTheServers);
        check("the bank gives and takes only what is possible", money::theBankKeepsTheLimits);
        check("parallel moves to and from the bank keep the sum", money::theBankKeepsTheSum);
        check("with a bank every server pays itself", money::everyServerPaysWithABank);
        new CoinChecks(this, core, money).run();
        new HistoryChecks(this, core, money).run();
        new ModeChecks(this, core, money).run();
        new PocketChecks(this, core, money).run();
        check("money commands of the console", () -> money.runsCommands(this::command));
        check(
                "Vault books",
                () -> onServer(() -> {
                    MoneyChecks.booksThroughVault(core);
                    return true;
                }));
        new SettingStoreChecks(this, core).run();
        new NetworkChecks(this, core).run();
        new PartyChecks(this, core).run();
        new WhitelistChecks(this, core).run();
        new PoolChecks(this, core).run();
        new InventoryEditChecks(this, core).run();
    }

    private void switchesFeatures(CyberEnteCore core) throws Exception {
        command("core features");
        command("core features disable names");
        eventually(() -> !core.getCoreConfig().isEnabled(CoreFeature.NAMES), "still on");
        isTrue(core.getCoreConfig().isEnabled(CoreFeature.PARTY), "switched the other one");
        command("core features enable names");
        eventually(() -> core.getCoreConfig().isEnabled(CoreFeature.NAMES), "still off");
    }

    /** The core waits for a restart, and the window says so. */
    private void switchesInTheWindow(CyberEnteCore core) throws Exception {
        FakePlayer player = new FakePlayer(this);
        onServer(() -> {
            MenuStyle.setting().saveHere(player.player(), MenuStyle.CHEST);
            return core.getRootCommand().execute(player.player(), "core", new String[] {"features"});
        });
        isTrue(player.chest().contains("names: an"), player.chest());
        for (String state : List.of("names: aus nach Neustart", "names: an")) {
            onServer(() -> {
                player.clickItem("names");
                return true;
            });
            eventually(() -> player.chest().contains(state + "\n"), "not " + state + ": " + player.chest());
        }
        isTrue(core.getCoreConfig().isEnabled(CoreFeature.NAMES), "not switched back");
    }

    /** CyberEnte does it, which is not there. */
    private void registerCommandsOfCyberEnte(CyberEnteCore core) {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            BrigadierCommands.register(event.registrar(), core.getCyberEnteCommands());
            BrigadierCommands.extend(event.registrar(), core.getGiveCommand());
        });
    }

    private List<String> suggestions(String line) throws Exception {
        return onServer(
                () -> getServer().getCommandMap().tabComplete(getServer().getConsoleSender(), line));
    }

    private void suggests(String line, String... expected) throws Exception {
        List<String> words = suggestions(line);
        isTrue(words != null && words.containsAll(List.of(expected)), "only " + words);
    }

    /** This test says in its own {@code cyberente-versions.properties} that it needs a core of the future. */
    private static void warnsAboutOldVersions() throws Exception {
        String log = Files.readString(Path.of("logs", "latest.log"));
        String version = getPlugin(CyberEnteCore.class).getPluginMeta().getVersion();
        String warning = "CyberEnte-Core " + version + " is too old: ServerTest 1 needs CyberEnte-Core 999.0.0";
        isTrue(log.contains(warning), "not in the log: " + warning);
    }

    /** The build writes them where they were up to 3.1.0. */
    private static void hasMoved() {
        Path own = getPlugin(CyberEnteCore.class).getDataFolder().toPath();
        isTrue(Files.exists(own.resolve("updater.json")), "updater.json did not move");
        isTrue(Files.notExists(own.resolveSibling("CyberEnte/updater.json")), "updater.json is still there");
        // The build writes mysql.json, as it was called up to 6.1.0; without a database there is a new file
        isTrue(Files.exists(own.resolve("database.json")), "no database.json");
        isTrue(Files.notExists(own.resolve("mysql.json")), "a new mysql.json");
        isTrue(Files.notExists(own.resolveSibling("CyberEnte/mysql.json")), "mysql.json is still there");
    }

    /** With a signature of the release workflow and a key that was thrown away; off until the owner wants it. */
    private static void checksSignatures() throws Exception {
        ReleaseSignatures signatures =
                new ReleaseSignatures(List.of("MCowBQYDK2VwAyEASNLv/2cUvwVYSAlWyJXMgfdfquIpSECrHIhPqUtffEs="));
        String sums = "fb8ce05502991565de98e3e21d9ab98151c1cd1715b14a3f7c349cba300cb2b9  CyberEnte-Core-paper.jar\n";
        String signature = "fe023f822191d8be GJREaMpQAh+tHUmxah1Tb5wnNuCFvGrr8MNaI6Gq55ojzRKS7u52Zoeb54wSYIgnEXul9adS"
                + "XHT3cGexYgoxDQ==\n";
        String repository = "CyberDuckSpace/minecraft-cyberente-core";
        SignatureStatus good = signatures.check(repository, "v6.1.0", sums, signature);
        SignatureStatus other = signatures.check(repository, "v6.2.0", sums, signature);
        isTrue(good == SignatureStatus.VALID && other == SignatureStatus.INVALID, good + " and " + other);
        Path file = getPlugin(CyberEnteCore.class).getDataFolder().toPath().resolve("updater.json");
        int switches = Files.readString(file).split("\"requireSignature\": false", -1).length - 1;
        isTrue(switches == 4, switches + " entries with requireSignature");
    }

    private boolean command(String line) throws Exception {
        return onServer(() -> getServer().dispatchCommand(getServer().getConsoleSender(), line));
    }

    /** {@code old-items.txt} was written by the Item-NBT-API 2.16.1: 41 slots with items of many kinds. */
    private static void readsOldItems() throws Exception {
        String old;
        try (InputStream file = CoreServerTest.class.getResourceAsStream("/old-items.txt")) {
            old = new String(file.readAllBytes(), StandardCharsets.UTF_8);
        }
        ItemStack[] items = NbtInventory.itemStackArrayFromBase64(old);
        isTrue(items.length == 41 && items[2] == null && items[40].getType() == Material.SHIELD, "wrong slots");
        isTrue(items[0].getEnchantmentLevel(Enchantment.SHARPNESS) == 5, "the sword lost its enchantment");
        ShulkerBox box = (ShulkerBox) ((BlockStateMeta) items[1].getItemMeta()).getBlockState();
        isTrue(items[0].equals(box.getInventory().getItem(3)), "the box lost the sword");
        ItemStack[] again = NbtInventory.itemStackArrayFromBase64(NbtInventory.itemStackArrayToBase64(items));
        isTrue(Arrays.equals(items, again), "the new format changes items");
    }

    private static void savesPlayer(CyberEnteCore core) throws Exception {
        UUID id = UUID.randomUUID();
        await(core.getDatabases().getPlayerDatabase().createOrUpdate(id, "Test"));
        isTrue(await(core.getDatabases().getPlayerDatabase().getPlayer(id)).isPresent(), "player is missing");
    }

    private static void countsStatsPerServer(CyberEnteCore core) throws Exception {
        PlayerDatabase players = core.getDatabases().getPlayerDatabase();
        UUID id = UUID.randomUUID();
        await(players.createOrUpdate(id, "Stats"));
        await(players.addPlaytime(List.of(id), 5));
        await(players.incrementDeaths(id));
        await(players.incrementDeaths(id));
        // Another server with its own stats (ADR-074)
        await(players.supplyAsync(
                "add stats of another server",
                session -> session.createNativeMutationQuery("INSERT INTO player_stats (scope, playerUuid, playtime,"
                                + " deaths) VALUES ('server:other', :uuid, 10, 1)")
                        .setParameter("uuid", id.toString())
                        .executeUpdate()));
        PlayerStats stats = await(players.getStats(id));
        isTrue(stats.equals(new PlayerStats(5, 2, 15, 3)), "wrong stats: " + stats);
        SQLPlayer player = await(players.getPlayer(id)).orElseThrow();
        isTrue(player.getPlaytime() == 5 && player.getDeaths() == 2, "the player shows other stats");
        isTrue(
                await(players.topByPlaytime(1000)).stream()
                        .anyMatch(top -> top.getUuid().equals(id.toString()) && top.getPlaytime() == 5),
                "missing in the top list");
        long saved = await(players.supplyAsync(
                "read the old column",
                session -> session.createNativeQuery("SELECT playtime FROM players WHERE uuid = :uuid", Long.class)
                        .setParameter("uuid", id.toString())
                        .getSingleResult()));
        isTrue(saved == 0, "the copy was saved into players");
    }

    private void copiesIntoANewGroup(CyberEnteCore core) throws Exception {
        PlayerDatabase players = core.getDatabases().getPlayerDatabase();
        String server = core.getCoreConfig().getServerId();
        UUID mine = UUID.randomUUID();
        UUID both = UUID.randomUUID();
        await(players.supplyAsync(
                "add stats before the group",
                session -> session.createNativeMutationQuery("INSERT INTO player_stats (scope, playerUuid, playtime,"
                                + " deaths) VALUES (:server, :mine, 7, 1), (:server, :both, 3, 3),"
                                + " ('group:copy', :both, 50, 0), (CONCAT(:server, '/arena'), :mine, 9, 0)")
                        .setParameter("server", server)
                        .setParameter("mine", mine.toString())
                        .setParameter("both", both.toString())
                        .executeUpdate()));
        Path file = Files.createTempFile("data-keys", ".json");
        Files.delete(file);
        List<Class<?>> stats = List.of(SQLPlayerStats.class);
        ScopeMoves before = new ScopeMoves(file, DataScopes.of(server, Map.of()), getLogger());
        await(players.supplyAsync("remember the key", session -> {
            session.doWork(connection -> before.run(connection, stats));
            return null;
        }));
        ScopeMoves after = new ScopeMoves(file, DataScopes.of(server, Map.of("copy", List.of("stats"))), getLogger());
        await(players.supplyAsync("change the key", session -> {
            session.doWork(connection -> after.run(connection, stats));
            return null;
        }));
        List<Object[]> rows = await(players.supplyAsync(
                "read the group",
                session -> session.createNativeQuery(
                                "SELECT playerUuid, playtime FROM player_stats WHERE scope = 'group:copy'"
                                        + " AND playerUuid IN (:players) ORDER BY playtime",
                                Object[].class)
                        .setParameterList("players", List.of(mine.toString(), both.toString()))
                        .getResultList()));
        isTrue(rows.size() == 2, "rows in the group: " + rows.size());
        isTrue(((Number) rows.get(0)[1]).longValue() == 7, "the missing row was not copied");
        isTrue(((Number) rows.get(1)[1]).longValue() == 50, "the group lost its own row");
        Long ofTheMode = await(players.supplyAsync(
                "read the mode in the group",
                session -> session.createNativeQuery(
                                "SELECT playtime FROM player_stats WHERE scope = 'group:copy/arena' AND playerUuid = :mine",
                                Long.class)
                        .setParameter("mine", mine.toString())
                        .getSingleResult()));
        isTrue(ofTheMode == 9, "the row of a mode was not copied");
        isTrue(Files.readString(file).contains("group:copy"), "the new key is not remembered");
    }

    private void startsWorldsWithoutVisitors() throws Exception {
        World main = getServer().getWorlds().getFirst();
        World own = onServer(() -> CustomWorldCreator.createWorld("test_rules", World.Environment.NORMAL, null));
        isTrue(!spawnsVisitors(own), "they are on in our world");
        isTrue(ruleOf(main, GameRules.SPAWN_PATROLS), "they are off in the main world");

        // Loading it again leaves alone what an admin has changed
        onServer(() -> own.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, true));
        onServer(() -> getServer().unloadWorld(own, true));
        World again = onServer(() -> CustomWorldCreator.createWorld("test_rules", World.Environment.NORMAL, null));
        isTrue(ruleOf(again, GameRules.SPAWN_WANDERING_TRADERS), "the change of an admin is gone");
        isTrue(!ruleOf(again, GameRules.SPAWN_PATROLS), "the patrols are back");
    }

    private static boolean spawnsVisitors(World world) {
        return ruleOf(world, GameRules.SPAWN_PATROLS) || ruleOf(world, GameRules.SPAWN_WANDERING_TRADERS);
    }

    private static boolean ruleOf(World world, GameRule<Boolean> rule) {
        return Boolean.TRUE.equals(world.getGameRuleValue(rule));
    }
}
