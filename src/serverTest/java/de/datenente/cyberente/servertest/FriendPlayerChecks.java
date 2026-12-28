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
import de.datenente.cyberente.friends.FriendActions;
import de.datenente.cyberente.friends.FriendAnswer;
import de.datenente.cyberente.friends.FriendSetting;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.network.Person;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.RegisteredListener;

/** Friends as players see them: command, menu, settings, joins and vanish, with players without a client. */
final class FriendPlayerChecks {

    private static final String OTHER = "friendland";

    /** More than a greeting takes. */
    private static final long GREETING_MILLIS = 3000;

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final FriendChecks checks;
    private final FriendActions actions;
    private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();

    FriendPlayerChecks(CoreServerTest test, CyberEnteCore core, FriendChecks checks) {
        this.test = test;
        this.core = core;
        this.checks = checks;
        this.actions = checks.friends().actions();
    }

    void run() {
        this.core.getNetwork().hidePlayers(player -> this.hidden.contains(player.getUniqueId()));
        this.test.check("/friend add reaches players who are offline", this::asksOfflinePlayers);
        this.test.check("the menu of friends answers a request", this::answersInTheMenu);
        this.test.check("friends in a chest and as form", this::showsOtherStyles);
        this.test.check("/settings has the settings of friends", this::switchesInTheSettings);
        this.test.check("the list and the jump know the other server", this::knowsTheOtherServer);
        this.test.check("requests from the time away are shown once", this::greetsWithRequests);
        this.test.check("friends hear who comes and goes, but nothing of vanish", this::tellsWhoComesAndGoes);
        this.core.getNetwork().hidePlayers(player -> false);
    }

    private FakePlayer player(String name) {
        FakePlayer player = new FakePlayer(this.test);
        player.answer("getName", args -> name);
        return player;
    }

    private void answers(FakePlayer player, String text) throws Exception {
        CoreServerTest.eventually(
                () -> player.lastMessage().contains(text), "no \"" + text + "\", but " + player.lastMessage());
    }

    private void asksOfflinePlayers() throws Exception {
        // Was here before there were friends
        UUID old = UUID.randomUUID();
        CoreServerTest.await(this.core.getDatabases().getPlayerDatabase().createOrUpdate(old, "Oldie"));
        FakePlayer lea = player("LeaOffline");
        this.checks.execute(lea, "add", "oldie");
        answers(lea, "Deine Anfrage an Oldie ist verschickt");
        FriendChecks.gives(FriendAnswer.ALREADY_REQUESTED, this.actions.add(Person.of(lea.player()), person(old)));
        this.checks.execute(lea, "add", "NobodyHasThisName");
        answers(lea, "war noch nie auf dem Server");
        // Somebody of the other server, who was never here
        Person far = FriendChecks.person("FarAway");
        CoreServerTest.await(this.actions.set(far, FriendSetting.NOTIFY, true));
        this.checks.execute(lea, "add", "FARAWAY");
        answers(lea, "Deine Anfrage an FarAway ist verschickt");
        this.checks.execute(lea, "requests");
        answers(lea, "An Oldie [Zurückziehen]");
        this.checks.execute(lea, "cancel", "Oldie");
        answers(lea, "zurückgezogen");
    }

    private static Person person(UUID id) {
        return new Person(id, "Oldie");
    }

    private void answersInTheMenu() throws Exception {
        FakePlayer lea = player("LeaMenu");
        Person mia = FriendChecks.person("MiaMenu");
        this.checks.execute(lea);
        answers(lea, "Du hast hier noch keine Freunde");
        FriendChecks.gives(FriendAnswer.REQUESTED, this.actions.add(mia, Person.of(lea.player())));
        this.checks.execute(lea);
        lea.click(lea.line("Anfragen (1 an dich)"));
        answers(lea, "Annehmen: MiaMenu");
        lea.click(lea.line("Annehmen: MiaMenu"));
        answers(lea, "\u25CF MiaMenu \u00B7 offline");
        lea.click(lea.line("MiaMenu"));
        answers(lea, "Freundschaft beenden");
        lea.click(lea.line("Freundschaft beenden"));
        answers(lea, "wirklich beenden?");
        lea.click(lea.line("Beenden"));
        answers(lea, "Du hast hier noch keine Freunde");
        CoreServerTest.isTrue(!this.checks.friends().areFriends(mia.id(), id(lea)), "still friends");
    }

    private void showsOtherStyles() throws Exception {
        FakePlayer lea = player("LeaStyle");
        this.checks.befriend(Person.of(lea.player()), FriendChecks.person("MiaStyle"));
        this.test.onServer(() -> {
            MenuStyle.CHEST.save(lea.player());
            return this.checks.friends().getCommands().getFirst().execute(lea.player(), "friend", new String[0]);
        });
        CoreServerTest.isTrue(lea.chest().contains("MiaStyle"), "not in the chest: " + lea.chest());
        lea.joinWith("Geyser");
        this.checks.execute(lea);
        CoreServerTest.isTrue(lea.dialogs() == 1, "no form on Bedrock");
        this.checks.execute(lea, "list");
        answers(lea, "MiaStyle \u00B7 offline");
    }

    private void switchesInTheSettings() throws Exception {
        String label = "Freunde: nachspringen erlauben";
        FakePlayer lea = player("LeaSettings");
        this.checks.execute(lea, "toggle");
        answers(lea, label + ": an");
        lea.click(lea.line(label));
        answers(lea, label + ": aus");
        this.checks.execute(lea, "toggle", "jump");
        answers(lea, label + ": an");
        this.checks.execute(lea, "toggle", "nothing");
        answers(lea, "Benutze /friend");
    }

    private void knowsTheOtherServer() throws Exception {
        FakePlayer lea = player("LeaJump");
        Person mia = FriendChecks.person("MiaJump");
        this.checks.befriend(Person.of(lea.player()), mia);
        this.checks.execute(lea, "jump", "MiaJump");
        answers(lea, "gerade nicht online");
        // Full, so nobody is sent away
        this.checks.sql("INSERT INTO network_servers (name, instance, host, port, bedrockHost, bedrockPort,"
                + " acceptsTransfers, onlinePlayers, maxPlayers, players, running, lastSeen) VALUES ('" + OTHER
                + "', 'x', 'h', 1, 'h', 1, TRUE, 1, 1, '{\"" + mia.id()
                + "\": \"MiaJump\"}', TRUE, UTC_TIMESTAMP(3) + INTERVAL 1 HOUR)");
        CoreServerTest.eventually(
                () -> this.core.getNetwork().servers().stream()
                        .anyMatch(server -> server.name().equals(OTHER)),
                "no other server");
        this.checks.execute(lea, "list");
        answers(lea, "\u25CF MiaJump \u00B7 Friendland [Hinterher]");
        this.checks.execute(lea, "jump", "miajump");
        answers(lea, "Friendland ist voll");
        CoreServerTest.await(this.actions.set(mia, FriendSetting.JUMP, false));
        this.checks.execute(lea, "jump", "MiaJump");
        answers(lea, "möchte nicht, dass Freunde nachspringen");
        CoreServerTest.await(this.actions.set(mia, FriendSetting.ONLINE, false));
        this.checks.execute(lea, "jump", "MiaJump");
        answers(lea, "gerade nicht online");
        this.checks.execute(lea, "list");
        answers(lea, "\u25CF MiaJump \u00B7 offline");
        this.checks.sql("DELETE FROM network_servers WHERE name = '" + OTHER + "'");
    }

    // region Come and go
    /** Only for the friends: the other listeners need a real player. */
    private void call(Event event, HandlerList handlers) throws Exception {
        this.test.onServer(() -> {
            for (RegisteredListener handler : handlers.getRegisteredListeners()) {
                if (handler.getListener().getClass().getSimpleName().equals("FriendPresence")) {
                    handler.callEvent(event);
                }
            }
            return true;
        });
    }

    private void join(FakePlayer player) throws Exception {
        call(new PlayerJoinEvent(player.player(), Component.empty()), PlayerJoinEvent.getHandlerList());
    }

    private void quit(FakePlayer player) throws Exception {
        Player left = player.player();
        call(
                new PlayerQuitEvent(left, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED),
                PlayerQuitEvent.getHandlerList());
    }

    private static UUID id(FakePlayer player) {
        return player.player().getUniqueId();
    }

    /** What the servers told each other about him. */
    private List<String> told(FakePlayer player) throws Exception {
        return this.checks.texts("SELECT kind FROM friend_events WHERE actorUuid = '" + id(player)
                + "' AND kind IN ('ONLINE', 'OFFLINE') ORDER BY id");
    }

    private void told(FakePlayer player, String... kinds) throws Exception {
        CoreServerTest.eventually(
                () -> told(player).equals(List.of(kinds)), player.player().getName() + ": " + told(player));
    }

    private String server(FakePlayer player) throws Exception {
        List<String> found =
                this.checks.texts("SELECT server FROM friend_players WHERE playerUuid = '" + id(player) + "'");
        return found.isEmpty() ? "?" : found.getFirst();
    }

    private void greetsWithRequests() throws Exception {
        FakePlayer lea = player("LeaGreeting");
        join(lea);
        told(lea, "ONLINE");
        // Somebody without a client stays there after the quit: the first greeting has to be over
        TimeUnit.MILLISECONDS.sleep(GREETING_MILLIS);
        quit(lea);
        // Written on another thread
        TimeUnit.MILLISECONDS.sleep(500);
        FriendChecks.gives(
                FriendAnswer.REQUESTED, this.actions.add(FriendChecks.person("Hopeful"), Person.of(lea.player())));
        join(lea);
        answers(lea, "Während du weg warst, kamen Freundschaftsanfragen von Hopeful");
        quit(lea);
        TimeUnit.MILLISECONDS.sleep(500);
        int before = lea.messages();
        join(lea);
        TimeUnit.MILLISECONDS.sleep(GREETING_MILLIS);
        CoreServerTest.isTrue(lea.messages() == before, "told again: " + lea.lastMessage());
        told(lea, "ONLINE");
    }

    private void tellsWhoComesAndGoes() throws Exception {
        FakePlayer goes = player("Goes");
        FakePlayer switches = player("Switches");
        FakePlayer vanishes = player("Vanishes");
        FakePlayer hides = player("Hides");
        this.hidden.add(id(hides));
        for (FakePlayer player : List.of(goes, switches, vanishes, hides)) join(player);
        for (FakePlayer player : List.of(goes, switches, vanishes)) told(player, "ONLINE");
        CoreServerTest.eventually(() -> server(hides).isEmpty(), "somebody hidden is known as online");
        this.hidden.add(id(vanishes));
        for (FakePlayer player : List.of(goes, switches, vanishes, hides)) quit(player);
        // Arrived on the other server
        this.checks.sql("UPDATE friend_players SET server = '" + OTHER + "' WHERE playerUuid = '" + id(switches) + "'");
        CoreServerTest.eventually(() -> server(vanishes).isEmpty(), "still online for the friends");
        told(goes, "ONLINE", "OFFLINE");
        TimeUnit.SECONDS.sleep(1);
        told(switches, "ONLINE");
        told(vanishes, "ONLINE");
        told(hides);
        CoreServerTest.isTrue(server(switches).equals(OTHER), "taken away from the other server");
        this.hidden.clear();
        // Visible again on the next join: like everybody who comes online
        join(vanishes);
        told(vanishes, "ONLINE", "ONLINE");
    }
    // endregion
}
