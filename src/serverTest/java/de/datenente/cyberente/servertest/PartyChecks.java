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
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.party.Parties;
import de.datenente.cyberente.party.Party;
import de.datenente.cyberente.party.PartyActions;
import de.datenente.cyberente.party.PartyListener;
import de.datenente.cyberente.party.PartyMember;
import de.datenente.cyberente.party.PartyProblem;
import de.datenente.cyberente.party.PartyRole;
import de.datenente.cyberente.party.PartySetting;
import de.datenente.cyberente.serverdata.DataKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** Parties of players who are not there; another server only exists as changes in the database. */
final class PartyChecks {

    private static final int MAX_MEMBERS = 8;
    private static final long SETTLE_MILLIS = 300;

    private final CoreServerTest test;
    private final Parties parties;
    private final PartyActions actions;
    private final PluginDatabase database;
    private final List<String> heard = new CopyOnWriteArrayList<>();

    /** Key of the parties of this server (ADR-074). */
    private final String scope;

    PartyChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.parties = core.getParties().orElseThrow();
        this.scope = core.getCoreConfig().getDataScopes().key(DataKind.PARTY);
        this.actions = this.parties.actions();
        this.database = core.getDatabases().openShared(core.getCoreConfig().getSharedDatabase(), test);
        this.parties.addListener(new PartyListener() {
            @Override
            public void joined(Party party, PartyMember member) {
                PartyChecks.this.heard.add("joined " + member.name());
            }

            @Override
            public void left(Party party, PartyMember member) {
                PartyChecks.this.heard.add("left " + member.name());
            }

            @Override
            public void dissolved(Party party) {
                PartyChecks.this.heard.add("dissolved " + party.members().size());
            }
        });
    }

    static void failsWithoutDatabase(CyberEnteCore core) throws Exception {
        Parties parties = core.getParties().orElseThrow();
        CoreServerTest.isTrue(!parties.isReady(), "ready without a database");
        CoreServerTest.isTrue(parties.of(UUID.randomUUID()).isEmpty(), "a party out of nowhere");
        try {
            CoreServerTest.await(parties.actions().invite(person("a"), person("b")));
        } catch (ExecutionException ex) {
            return;
        }
        throw new AssertionError("invited without a database");
    }

    void run() {
        this.test.check("parties are ready", () -> CoreServerTest.eventually(this.parties::isReady, "not ready"));
        this.test.check("/party, /p and /pc are there", () -> {
            for (String command : List.of("party", "p", "pc")) {
                CoreServerTest.isTrue(
                        this.test.getServer().getCommandMap().getCommand(command) != null, "no /" + command);
            }
        });
        this.test.check("invite, accept, kick and leave", this::livesItsLife);
        this.test.check("the next one leads when the leader leaves", this::keepsALeader);
        this.test.check("another server changes the party", this::hearsOtherServers);
        this.test.check("messages reach the other servers", this::writesMessages);
        this.test.check("old invitations end a party of one", this::forgetsInvitations);
        this.test.check("nobody gets into a full party at the same time", this::staysWithinTheLimit);
        this.test.check("nobody is in two parties", this::joinsOnlyOne);
        this.test.check("two players who invite each other get together", this::invitesEachOther);
    }

    private void livesItsLife() throws Exception {
        Person lea = person("Lea");
        Person mia = person("Mia");
        Person max = person("Max");
        works(this.actions.invite(lea, mia));
        Party party = partyOf(lea);
        CoreServerTest.isTrue(party.isLeader(lea.id()) && party.members().size() == 1, "wrong new party");
        CoreServerTest.isTrue(this.parties.of(mia.id()).isEmpty(), "in the party without asking");
        refused(PartyProblem.ALREADY_INVITED, this.actions.invite(lea, mia));
        works(this.actions.accept(mia, party.id()));
        refused(PartyProblem.LEAVE_FIRST, this.actions.accept(mia, party.id()));
        refused(PartyProblem.NOT_ALLOWED, this.actions.invite(mia, max));
        works(this.actions.set(lea, PartySetting.INVITES, true));
        works(this.actions.invite(mia, max));
        works(this.actions.deny(max, party.id()));
        refused(PartyProblem.NO_INVITE, this.actions.accept(max, party.id()));
        works(this.actions.promote(lea, mia.id()));
        works(this.actions.follow(mia, false));
        PartyMember member = partyOf(mia).member(mia.id()).orElseThrow();
        CoreServerTest.isTrue(member.role() == PartyRole.CO_LEADER && !member.follows(), "role or following is lost");
        refused(PartyProblem.ONLY_LEADER, this.actions.kick(mia, lea.id()));
        heard("joined Lea", "joined Mia");
        works(this.actions.kick(lea, mia.id()));
        CoreServerTest.isTrue(this.parties.of(lea.id()).isEmpty(), "alone in a party");
        heard("joined Lea", "joined Mia", "left Mia", "dissolved 1");
        refused(PartyProblem.NO_PARTY, this.actions.leave(lea));
    }

    private void keepsALeader() throws Exception {
        Person lea = person("Lea");
        Person mia = person("Mia");
        Person max = person("Max");
        group(lea, mia, max);
        works(this.actions.promote(lea, max.id()));
        works(this.actions.leave(lea));
        CoreServerTest.isTrue(partyOf(mia).isLeader(max.id()), "the co-leader does not lead");
        works(this.actions.transfer(max, mia.id()));
        Party party = partyOf(mia);
        CoreServerTest.isTrue(
                party.isLeader(mia.id())
                        && party.leads(max.id())
                        && party.members().size() == 2,
                "not handed over");
    }

    private void hearsOtherServers() throws Exception {
        Person lea = person("Lea");
        Person mia = person("Mia");
        Person tom = person("Tom");
        group(lea, mia);
        UUID party = partyOf(lea).id();
        forget();
        // A server with its own parties writes into the same tables (ADR-074)
        UUID elsewhere = UUID.randomUUID();
        sql(member("server:other", tom, elsewhere), event("server:other", elsewhere, "JOINED", tom));
        TimeUnit.MILLISECONDS.sleep(SETTLE_MILLIS);
        CoreServerTest.isTrue(this.parties.of(tom.id()).isEmpty(), "Tom is in a party of another server");
        CoreServerTest.isTrue(this.heard.isEmpty(), "heard of a party of another server: " + this.heard);
        sql(member(this.scope, tom, party), event(party, "JOINED", tom));
        CoreServerTest.eventually(() -> this.parties.of(tom.id()).isPresent(), "Tom is missing");
        heard("joined Tom");
        // A newer version may tell what this one does not know
        sql(
                "DELETE FROM party_members WHERE scope = '" + this.scope + "' AND playerUuid = '" + tom.id() + "'",
                event(party, "FROM_THE_FUTURE", tom));
        CoreServerTest.eventually(() -> this.parties.of(tom.id()).isEmpty(), "Tom is still there");
        heard("joined Tom", "left Tom");
        CoreServerTest.isTrue(this.parties.isReady(), "an unknown event broke the parties");
    }

    private void writesMessages() throws Exception {
        Person lea = person("Lea");
        group(lea, person("Mia"));
        String text = "<red>Hallo</red> \u2764 '; DROP";
        works(this.actions.chat(lea, text));
        String stored = CoreServerTest.await(this.database.supplyAsync(
                "read the chat",
                session -> session.createNativeQuery(
                                "SELECT text FROM party_events WHERE kind = 'CHAT' AND actorUuid = '" + lea.id() + "'",
                                String.class)
                        .getSingleResult()));
        CoreServerTest.isTrue(stored.equals(text), "changed to " + stored);
        refused(PartyProblem.NO_PARTY, this.actions.chat(person("Nobody"), text));
    }

    private void forgetsInvitations() throws Exception {
        Person lea = person("Lea");
        works(this.actions.invite(lea, person("Mia")));
        UUID party = partyOf(lea).id();
        forget();
        sql("UPDATE party_invites SET created = created - INTERVAL 61 SECOND WHERE partyId = '" + party + "'");
        CoreServerTest.eventually(() -> this.parties.of(lea.id()).isEmpty(), "still in a party");
        heard("dissolved 1");
    }

    private void staysWithinTheLimit() throws Exception {
        Person lea = person("Lea");
        group(lea, person("Mia"));
        UUID party = partyOf(lea).id();
        List<Person> guests = new ArrayList<>();
        for (int i = 0; i < 2 * MAX_MEMBERS; i++) {
            guests.add(person("Guest" + i));
            sql("INSERT INTO party_invites (scope, partyId, playerUuid, playerName, inviterUuid, inviterName,"
                    + " answered, created) VALUES ('" + this.scope + "', '" + party + "', '"
                    + guests.get(i).id() + "', 'Guest', '" + lea.id()
                    + "', 'Lea', FALSE, UTC_TIMESTAMP(3))");
        }
        List<CompletableFuture<Optional<PartyProblem>>> answers =
                guests.stream().map(guest -> this.actions.accept(guest, party)).toList();
        int inside = 2;
        for (CompletableFuture<Optional<PartyProblem>> answer : answers) {
            Optional<PartyProblem> problem = CoreServerTest.await(answer);
            if (problem.isEmpty()) inside++;
            else CoreServerTest.isTrue(problem.get() == PartyProblem.FULL, "refused with " + problem);
        }
        CoreServerTest.isTrue(inside == MAX_MEMBERS, inside + " got in");
        CoreServerTest.isTrue(partyOf(lea).members().size() == MAX_MEMBERS, "wrong size");
    }

    private void joinsOnlyOne() throws Exception {
        for (int i = 0; i < 10; i++) {
            Person mia = person("Mia");
            Person lea = person("Lea");
            Person tom = person("Tom");
            group(lea, person("A"));
            group(tom, person("B"));
            works(this.actions.invite(lea, mia));
            works(this.actions.invite(tom, mia));
            CompletableFuture<Optional<PartyProblem>> first =
                    this.actions.accept(mia, partyOf(lea).id());
            CompletableFuture<Optional<PartyProblem>> second =
                    this.actions.accept(mia, partyOf(tom).id());
            boolean firstWorked = CoreServerTest.await(first).isEmpty();
            boolean secondWorked = CoreServerTest.await(second).isEmpty();
            CoreServerTest.isTrue(firstWorked != secondWorked, "joined both or none");
        }
    }

    private void invitesEachOther() throws Exception {
        for (int i = 0; i < 10; i++) {
            Person lea = person("Lea");
            Person tom = person("Tom");
            works(this.actions.invite(lea, tom));
            works(this.actions.invite(tom, lea));
            CompletableFuture<Optional<PartyProblem>> first =
                    this.actions.accept(lea, partyOf(tom).id());
            CompletableFuture<Optional<PartyProblem>> second =
                    this.actions.accept(tom, partyOf(lea).id());
            boolean firstWorked = CoreServerTest.await(first).isEmpty();
            boolean secondWorked = CoreServerTest.await(second).isEmpty();
            CoreServerTest.isTrue(firstWorked != secondWorked, "both or none went to the other");
            CoreServerTest.isTrue(partyOf(lea).contains(tom.id()), "not together");
        }
    }

    // region Helpers
    private static Person person(String name) {
        return new Person(UUID.randomUUID(), name);
    }

    private void group(Person leader, Person... others) throws Exception {
        for (Person other : others) {
            works(this.actions.invite(leader, other));
            works(this.actions.accept(other, partyOf(leader).id()));
        }
    }

    /** This server knows its own changes at once. */
    private Party partyOf(Person player) {
        return this.parties.of(player.id()).orElseThrow(() -> new AssertionError(player.name() + " is in no party"));
    }

    private static void works(CompletableFuture<Optional<PartyProblem>> answer) throws Exception {
        Optional<PartyProblem> problem = CoreServerTest.await(answer);
        CoreServerTest.isTrue(problem.isEmpty(), "refused with " + problem);
    }

    private static void refused(PartyProblem expected, CompletableFuture<Optional<PartyProblem>> answer)
            throws Exception {
        Optional<PartyProblem> problem = CoreServerTest.await(answer);
        CoreServerTest.isTrue(problem.equals(Optional.of(expected)), "expected " + expected + ", got " + problem);
    }

    private void heard(String... expected) throws Exception {
        CoreServerTest.eventually(
                () -> this.heard.equals(List.of(expected)), "expected " + List.of(expected) + ", heard " + this.heard);
    }

    /** What is told on the server before is heard first. */
    private void forget() throws Exception {
        TimeUnit.MILLISECONDS.sleep(SETTLE_MILLIS);
        this.heard.clear();
    }

    private String event(UUID party, String kind, Person target) {
        return event(this.scope, party, kind, target);
    }

    private static String event(String scope, UUID party, String kind, Person target) {
        return "INSERT INTO party_events (scope, partyId, kind, targetUuid, targetName, text, created) VALUES ('"
                + scope + "', '" + party + "', '" + kind + "', '" + target.id() + "', '" + target.name()
                + "', '', UTC_TIMESTAMP(3))";
    }

    private static String member(String scope, Person player, UUID party) {
        return "INSERT INTO party_members (scope, playerUuid, partyId, name, role, follows, joined, lastSeen) VALUES ('"
                + scope + "', '" + player.id() + "', '" + party + "', '" + player.name()
                + "', 'MEMBER', TRUE, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3))";
    }

    /** All in one transaction. */
    private void sql(String... statements) throws Exception {
        CoreServerTest.await(this.database.supplyAsync("prepare the check", session -> {
            for (String statement : statements) {
                session.createNativeMutationQuery(statement).executeUpdate();
            }
            return null;
        }));
    }
    // endregion
}
