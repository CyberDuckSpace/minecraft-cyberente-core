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
package de.datenente.cyberente.party;

import de.datenente.cyberente.hibernate.SharedState;
import de.datenente.cyberente.network.Person;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.hibernate.Session;

/**
 * Everything players can do with parties, from any thread. The answers come on a database thread: empty if it worked,
 * then {@link Parties} already has the new state; they fail if the database is down. All players concerned are told on
 * their servers. The rules are checked, but not the permission.
 */
public final class PartyActions {

    private final SharedState state;
    private final PartyChanges changes;

    PartyActions(SharedState state, PartyChanges changes) {
        this.state = state;
        this.changes = changes;
    }

    // region Join and leave
    /** The first invitation of a player without a party creates one. */
    public CompletableFuture<Optional<PartyProblem>> invite(Person inviter, Person target) {
        return run("invite a player", session -> this.changes.invite(session, inviter, target));
    }

    /** Without the warnings of {@link JoinWarning}, those are for the command. */
    public CompletableFuture<Optional<PartyProblem>> accept(Person player, UUID party) {
        return run("join a party", session -> this.changes.accept(session, player, party));
    }

    public CompletableFuture<Optional<PartyProblem>> deny(Person player, UUID party) {
        return run("deny an invitation", session -> this.changes.deny(session, player, party));
    }

    public CompletableFuture<Optional<PartyProblem>> leave(Person player) {
        return run("leave a party", session -> this.changes.leave(session, player));
    }

    public CompletableFuture<Optional<PartyProblem>> kick(Person actor, UUID target) {
        return run("kick a player", session -> this.changes.kick(session, actor, target));
    }
    // endregion

    // region Roles and settings
    public CompletableFuture<Optional<PartyProblem>> promote(Person actor, UUID target) {
        return run("promote a player", session -> this.changes.promote(session, actor, target));
    }

    public CompletableFuture<Optional<PartyProblem>> demote(Person actor, UUID target) {
        return run("demote a player", session -> this.changes.demote(session, actor, target));
    }

    public CompletableFuture<Optional<PartyProblem>> transfer(Person actor, UUID target) {
        return run("transfer a party", session -> this.changes.transfer(session, actor, target));
    }

    public CompletableFuture<Optional<PartyProblem>> set(Person actor, PartySetting setting, boolean on) {
        return run("change a setting", session -> this.changes.set(session, actor, setting, on));
    }

    /** Whether the player comes along when the leader switches the server. */
    public CompletableFuture<Optional<PartyProblem>> follow(Person player, boolean follows) {
        return run("change following", session -> this.changes.follow(session, player, follows));
    }
    // endregion

    public CompletableFuture<Optional<PartyProblem>> chat(Person player, String text) {
        return run("send a message", session -> this.changes.chat(session, player, text));
    }

    CompletableFuture<Optional<PartyProblem>> switched(Person leader, String from, String to) {
        return run("tell about a switch", session -> this.changes.switched(session, leader, from, to));
    }

    private CompletableFuture<Optional<PartyProblem>> run(
            String action, Function<Session, Optional<PartyProblem>> work) {
        return this.state.change(action, work, Optional::isEmpty);
    }
}
