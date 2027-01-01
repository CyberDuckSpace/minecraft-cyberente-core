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
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.npc.NpcKind;
import de.datenente.cyberente.npc.NpcLook;
import de.datenente.cyberente.npc.Npcs;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

/** {@code /npc} with real entities and players without a client. */
final class NpcChecks {

    private static final Path FILE = Path.of("plugins/CyberEnte-Core/npcs.json");
    private static final Pattern NUMBER = Pattern.compile("NPC (\\d+)");

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final Command command;
    private final World world;
    private final Location place;
    private final FakePlayer admin;

    private final Set<String> denied = ConcurrentHashMap.newKeySet();
    private final List<String> ran = new CopyOnWriteArrayList<>();
    private final List<String> clicks = new CopyOnWriteArrayList<>();
    private volatile Entity lookedAt;
    private volatile Location wentTo;

    NpcChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
        this.command = core.getNpcs().getCommands().getFirst();
        this.world = test.getServer().getWorlds().getFirst();
        this.place = new Location(this.world, 40.5, 100, 40.5, 90, 20);
        this.admin = newPlayer();
        this.admin.answer("hasPermission", args -> !this.denied.contains(args[0].toString()));
    }

    /** Everybody has his own pause between two clicks. */
    private FakePlayer newPlayer() {
        FakePlayer player = new FakePlayer(this.test);
        player.answer("getLocation", args -> this.place.clone());
        player.answer("getEyeLocation", args -> eyes());
        player.answer("performCommand", args -> this.ran.add((String) args[0]));
        player.answer("teleportAsync", args -> {
            this.wentTo = (Location) args[0];
            return CompletableFuture.completedFuture(true);
        });
        return player;
    }

    /** From above down to {@link #lookedAt}, or into the sky. */
    private Location eyes() {
        Entity target = this.lookedAt;
        Location eyes =
                (target == null ? this.place : target.getLocation()).clone().add(0, 4, 0);
        eyes.setPitch(target == null ? -90 : 90);
        return eyes;
    }

    void run() {
        this.test.check("/npc is there and knows the NPCs of its file", this::startsWithTheFile);
        this.test.check("an NPC of the file that is gone is shown and removed", this::findsTheLostOne);
        this.test.check("an NPC runs a command as the player", this::runsAsPlayer);
        this.test.check("an NPC runs a command as the console", this::runsAsConsole);
        this.test.check("only who may gives the console a command", this::protectsTheConsole);
        this.test.check("name, look and job of an NPC change", this::changes);
        this.test.check("NPCs of /server npc and /bank npc still work", this::takesOldOnes);
        this.test.check("a figure somebody has built has no command", this::ignoresForgedOnes);
        this.test.check("other plugins add kinds", this::takesOtherKinds);
        this.test.check("an NPC a plugin has placed itself is handed over", this::takesOneOver);
        this.test.check("the list leads to an NPC", this::goesThere);
        this.test.check("/npc remove takes the next one that is clicked", this::removesByClick);
        this.test.check("a killed NPC leaves the list", this::forgetsKilledOnes);
        this.test.check("an NPC is still there after its chunk was unloaded", this::survivesTheUnload);
    }

    // region Tools
    private void execute(FakePlayer player, String line) throws Exception {
        this.test.onRegion(this.place, () -> this.command.execute(player.player(), "npc", line.split(" ")));
    }

    /** Places an NPC and looks at it. */
    private Mannequin create(String job) throws Exception {
        load(this.place);
        execute(this.admin, "create " + job);
        Matcher number = NUMBER.matcher(this.admin.lastMessage());
        CoreServerTest.isTrue(number.find(), this.admin.lastMessage());
        Mannequin npc = this.test.onRegion(this.place, () -> newest());
        this.lookedAt = npc;
        return npc;
    }

    private Mannequin newest() {
        Mannequin newest = null;
        for (Entity entity : this.place.getChunk().getEntities()) {
            if (entity instanceof Mannequin npc && (newest == null || npc.getEntityId() > newest.getEntityId())) {
                newest = npc;
            }
        }
        return newest;
    }

    private int number() {
        Matcher number = NUMBER.matcher(this.admin.lastMessage());
        CoreServerTest.isTrue(number.find(), this.admin.lastMessage());
        return Integer.parseInt(number.group(1));
    }

    private void load(Location where) throws Exception {
        CoreServerTest.await(where.getWorld().getChunkAtAsync(where));
        this.test.onRegion(where, () -> where.getChunk().addPluginChunkTicket(this.test));
    }

    private void click(FakePlayer player, Entity npc) throws Exception {
        this.test.onRegion(this.place, () -> {
            PlayerInteractEntityEvent event = new PlayerInteractEntityEvent(player.player(), npc, EquipmentSlot.HAND);
            CoreServerTest.isTrue(!event.callEvent(), "the click does something else too");
            return true;
        });
    }

    /** The whole list as one text. */
    private String list() throws Exception {
        StringBuilder text = new StringBuilder();
        CommandSender console = Bukkit.createCommandSender(
                line -> text.append(FakePlayer.plain(line)).append('\n'));
        this.test.onRegion(this.place, () -> this.command.execute(console, "npc", new String[] {"list"}));
        return text.toString();
    }

    private static boolean isInLog(String text) throws IOException {
        return Files.readString(Path.of("logs/latest.log")).contains(text);
    }

    private String nameOf(Mannequin npc) throws Exception {
        return this.test.onRegion(this.place, () -> npc.customName() == null ? "" : FakePlayer.plain(npc.customName()));
    }

    private void remove(Mannequin npc) throws Exception {
        this.lookedAt = npc;
        execute(this.admin, "remove");
        CoreServerTest.isTrue(this.admin.lastMessage().contains("ist weg"), this.admin.lastMessage());
        CoreServerTest.eventually(() -> this.test.onRegion(this.place, () -> !npc.isValid()), "still there");
    }
    // endregion

    // region Checks
    private void startsWithTheFile() throws Exception {
        CoreServerTest.isTrue(this.test.getServer().getCommandMap().getCommand("npc") != null, "no command");
        CoreServerTest.isTrue(list().contains("bank \u00b7 world 4000 100 4000"), list());
        execute(this.admin, "remove 7");
        CoreServerTest.isTrue(this.admin.lastMessage().contains("/npc tp 7"), "it may still stand there");
    }

    private void findsTheLostOne() throws Exception {
        load(new Location(this.world, 4000.5, 100, 4000.5));
        CoreServerTest.eventually(() -> list().contains("steht nicht mehr da"), "not shown as gone");
        FakePlayer reader = newPlayer();
        MenuStyle.CHEST.save(reader.player());
        execute(reader, "list");
        this.ran.clear();
        this.test.onRegion(this.place, () -> {
            reader.clickItem("steht nicht mehr da");
            return true;
        });
        CoreServerTest.eventually(() -> this.ran.equals(List.of("npc remove 7")), "ran " + this.ran);
        this.ran.clear();
        this.test.onServer(() ->
                this.test.getServer().dispatchCommand(this.test.getServer().getConsoleSender(), "npc remove 7"));
        CoreServerTest.isTrue(!list().contains("4000"), list());
    }

    private void runsAsPlayer() throws Exception {
        Mannequin npc = create("command /hello {player}");
        CoreServerTest.isTrue(list().contains("command hello {player} \u00b7 world 40 100 40"), list());
        CoreServerTest.eventually(() -> Files.readString(FILE).contains("hello {player}"), "not saved");
        FakePlayer player = newPlayer();
        click(player, npc);
        click(player, npc);
        CoreServerTest.isTrue(this.ran.equals(List.of("hello Fake")), "ran " + this.ran);
        remove(npc);
        CoreServerTest.eventually(() -> !list().contains("hello"), "still in the list");
    }

    private void runsAsConsole() throws Exception {
        Mannequin npc = create("command admin say npc-check {player}");
        click(newPlayer(), npc);
        CoreServerTest.eventually(() -> isInLog("[Server] npc-check Fake"), "the console did nothing");
        FakePlayer evil = newPlayer();
        evil.answer("getName", args -> "@a");
        click(evil, npc);
        CoreServerTest.isTrue(evil.lastMessage().contains("deinem Namen"), evil.lastMessage());
        remove(npc);
    }

    private void protectsTheConsole() throws Exception {
        this.denied.add("cyberente.npc.admin");
        String before = list();
        execute(this.admin, "create command admin op Fake");
        CoreServerTest.isTrue(this.admin.lastMessage().contains("darfst du nicht"), this.admin.lastMessage());
        this.denied.add("cyberente.npc");
        execute(this.admin, "create command hello");
        CoreServerTest.isTrue(list().equals(before), "it is there");
        this.denied.clear();
    }

    private void changes() throws Exception {
        Mannequin npc = create("command hello");
        CoreServerTest.eventually(() -> nameOf(npc).equals("NPC"), "no name");
        execute(this.admin, "name <gold>Goldener Helfer");
        execute(this.admin, "skin alex");
        CoreServerTest.eventually(() -> nameOf(npc).equals("Goldener Helfer"), "not renamed");
        CoreServerTest.isTrue(body(npc).endsWith("slim/alex"), body(npc));
        execute(this.admin, "set bank");
        CoreServerTest.isTrue(list().contains("Goldener Helfer \u00b7 bank"), list());
        execute(this.admin, "name");
        execute(this.admin, "skin default");
        CoreServerTest.eventually(() -> nameOf(npc).equals("Bank"), "has not the name of its kind");
        CoreServerTest.isTrue(body(npc).isEmpty(), body(npc));
        remove(npc);
    }

    private String body(Mannequin npc) throws Exception {
        return this.test.onRegion(this.place, () -> {
            var body = npc.getProfile().skinPatch().body();
            return body == null ? "" : body.asString();
        });
    }

    /** Like Core 3.1.6 has placed them. */
    private Mannequin spawnMarked(String mark, String job, Location where) throws Exception {
        load(where);
        return this.test.onRegion(
                where,
                () -> this.world.spawn(where, Mannequin.class, npc -> {
                    npc.getPersistentDataContainer()
                            .set(new NamespacedKey("cyberente", mark), PersistentDataType.STRING, job);
                    npc.getPersistentDataContainer()
                            .set(
                                    new NamespacedKey("cyberente", "network_npc_place"),
                                    PersistentDataType.LIST.doubles(),
                                    List.of(where.x(), where.y(), where.z()));
                }));
    }

    private void takesOldOnes() throws Exception {
        // Not in the same place: nobody could tell which one is looked at
        Mannequin server = spawnMarked("network_server", "space", this.place);
        Mannequin bank = spawnMarked("bank_npc", "bank", this.place.clone().add(3, 0, 0));
        CoreServerTest.isTrue(list().contains("server space") && list().contains("Bank \u00b7 bank \u00b7"), list());
        CoreServerTest.eventually(() -> nameOf(server).contains("Space"), "the server has no name");
        CoreServerTest.isTrue(
                this.test.onRegion(
                                this.place,
                                () -> server.getEquipment().getItemInMainHand().getType())
                        == Material.COMPASS,
                "no clothes");
        FakePlayer player = newPlayer();
        click(player, bank);
        CoreServerTest.isTrue(player.lastMessage().contains("geschlossen"), player.lastMessage());
        FakePlayer traveller = newPlayer();
        click(traveller, server);
        CoreServerTest.isTrue(traveller.messages() == 1, "the server says nothing");
        remove(server);
        remove(bank);
        CoreServerTest.eventually(() -> !list().contains("server space"), "still in the list");
    }

    private void ignoresForgedOnes() throws Exception {
        load(this.place);
        Mannequin forged = this.test.onRegion(
                this.place,
                () -> this.world.spawn(
                        this.place,
                        Mannequin.class,
                        npc -> npc.getPersistentDataContainer()
                                .set(
                                        new NamespacedKey("cyberente", "npc"),
                                        PersistentDataType.STRING,
                                        "command admin op Fake")));
        FakePlayer player = newPlayer();
        click(player, forged);
        CoreServerTest.isTrue(player.lastMessage().contains("nichts zu tun"), player.lastMessage());
        CoreServerTest.isTrue(list().contains("ohne Aufgabe"), list());
        remove(forged);
    }

    private void takesOtherKinds() throws Exception {
        this.core.getNpcs().register(new NpcKind() {
            @Override
            public String id() {
                return "test";
            }

            @Override
            public boolean needsTarget() {
                return true;
            }

            @Override
            public List<String> targets() {
                return List.of("Farm", "Mine");
            }

            @Override
            public NpcLook look(String target) {
                return new NpcLook(Component.text("Zur " + target), Component.empty(), null);
            }

            @Override
            public void click(Player player, String target) {
                NpcChecks.this.clicks.add(target);
            }
        });
        List<String> words = this.test.onServer(() -> this.test
                .getServer()
                .getCommandMap()
                .tabComplete(this.test.getServer().getConsoleSender(), "npc create test f"));
        CoreServerTest.isTrue(words.equals(List.of("Farm")), "suggests " + words);
        Mannequin npc = create("test farm");
        CoreServerTest.eventually(() -> nameOf(npc).equals("Zur Farm"), "no name");
        click(newPlayer(), npc);
        CoreServerTest.isTrue(this.clicks.equals(List.of("Farm")), "clicks " + this.clicks);
        remove(npc);
    }

    /** With a second figure in its place, which must not change anything. */
    private void takesOneOver() throws Exception {
        NpcKind kind = new NpcKind() {
            @Override
            public String id() {
                return "adopted";
            }

            @Override
            public NpcLook look(String target) {
                return new NpcLook(Component.text("Nova"), Component.empty(), null);
            }

            @Override
            public void click(Player player, String target) {
                NpcChecks.this.clicks.add(id());
            }
        };
        this.clicks.clear();
        this.core.getNpcs().register(kind);
        Mannequin npc = spawnMarked("some_plugin", "nova", this.place);
        Mannequin standIn = this.test.onRegion(this.place, () -> {
            this.core.getNpcs().adopt(npc, kind);
            return this.world.spawn(
                    this.place, Mannequin.class, figure -> this.core.getNpcs().standIn(figure, npc));
        });
        CoreServerTest.isTrue(list().contains("Nova \u00b7 adopted \u00b7 world 40 100 40"), list());
        CoreServerTest.isTrue(list().contains("NPCs (1)"), "twice in the list: " + list());
        CoreServerTest.isTrue(this.core.getNpcs().lookOf(npc, kind).isPresent(), "has no look");
        CoreServerTest.isTrue(this.core.getNpcs().isNpc(npc), "not an NPC");
        CoreServerTest.isTrue(
                this.core.getNpcs().kindOf(npc).equals(Optional.of(kind.id())), "another kind than its own");
        CoreServerTest.isTrue(this.core.getNpcs().kindOf(standIn).isEmpty(), "the other figure has a kind");
        CoreServerTest.isTrue(!this.core.getNpcs().isNpc(standIn), "the other figure is an NPC of its own");
        click(newPlayer(), npc);
        click(newPlayer(), standIn);
        CoreServerTest.isTrue(this.clicks.equals(List.of("adopted", "adopted")), "clicks " + this.clicks);
        this.lookedAt = standIn;
        execute(this.admin, "set bank");
        CoreServerTest.isTrue(this.core.getNpcs().lookOf(npc, kind).isEmpty(), "still the look of the kind");
        CoreServerTest.isTrue(
                this.core.getNpcs().kindOf(npc).equals(Optional.of(Npcs.BANK_KIND)), "still the kind from before");
        this.test.onRegion(this.place, () -> {
            standIn.remove();
            return true;
        });
        CoreServerTest.isTrue(
                list().contains("Bank \u00b7 bank \u00b7 world 40"), "gone with the other figure: " + list());
        remove(npc);
    }

    private void goesThere() throws Exception {
        Mannequin npc = create("bank");
        int number = number();
        FakePlayer reader = newPlayer();
        MenuStyle.CHEST.save(reader.player());
        execute(reader, "list");
        this.ran.clear();
        CoreServerTest.isTrue(reader.chest().contains("Bank"), reader.chest());
        this.test.onRegion(this.place, () -> {
            reader.clickItem("Bank");
            return true;
        });
        CoreServerTest.eventually(() -> this.ran.equals(List.of("npc tp " + number)), "ran " + this.ran);
        execute(this.admin, "tp " + number);
        CoreServerTest.isTrue(
                this.wentTo != null && this.wentTo.distanceSquared(this.place) < 0.01, "went to " + this.wentTo);
        CoreServerTest.isTrue(this.wentTo.getYaw() == 90, "looks to " + this.wentTo.getYaw());
        remove(npc);
    }

    private void removesByClick() throws Exception {
        Mannequin npc = create("bank");
        this.lookedAt = null;
        FakePlayer remover = newPlayer();
        execute(remover, "remove");
        CoreServerTest.isTrue(remover.lastMessage().contains("30 Sekunden"), remover.lastMessage());
        click(remover, npc);
        CoreServerTest.isTrue(remover.lastMessage().contains("ist weg"), remover.lastMessage());
        CoreServerTest.eventually(() -> list().contains("noch keine NPCs"), "still in the list");
    }

    private void forgetsKilledOnes() throws Exception {
        Mannequin npc = create("bank");
        this.test.onRegion(this.place, () -> {
            npc.setHealth(0);
            return true;
        });
        CoreServerTest.eventually(() -> list().contains("noch keine NPCs"), "still in the list");
    }

    private void survivesTheUnload() throws Exception {
        Mannequin npc = create("command hello");
        this.test.onRegion(this.place, () -> this.place.getChunk().removePluginChunkTicket(this.test));
        CoreServerTest.eventually(
                () -> !this.world.isChunkLoaded(this.place.getBlockX() >> 4, this.place.getBlockZ() >> 4),
                "the chunk stays loaded");
        CoreServerTest.isTrue(list().contains("command hello"), "forgotten with the chunk");
        load(this.place);
        CoreServerTest.eventually(() -> this.test.onRegion(this.place, () -> newest() != null), "it did not come back");
        Mannequin again = this.test.onRegion(this.place, this::newest);
        CoreServerTest.isTrue(again.getUniqueId().equals(npc.getUniqueId()), "another one");
        CoreServerTest.isTrue(list().contains("command hello") && !list().contains("steht nicht mehr da"), list());
        this.ran.clear();
        click(newPlayer(), again);
        CoreServerTest.isTrue(this.ran.equals(List.of("hello")), "ran " + this.ran);
        // It stays: the build looks into the file after the stop
    }
    // endregion
}
