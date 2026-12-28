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
package de.datenente.cyberente.friends;

import de.datenente.cyberente.hibernate.SharedState;
import de.datenente.cyberente.network.Person;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.hibernate.Session;

/**
 * Everything players can do about friends, from any thread. The answers come on a database thread, {@link Friends} already
 * has the new state then; they fail if the database is down. The other player is told on his server. The rules are
 * checked, but not the permission.
 */
public final class FriendActions {

    private final SharedState state;
    private final FriendChanges changes;

    FriendActions(SharedState state, FriendChanges changes) {
        this.state = state;
        this.changes = changes;
    }

    /** Asks somebody, who may be offline. If he has asked before, both are friends at once. */
    public CompletableFuture<FriendAnswer> add(Person actor, Person target) {
        return run("ask a friend", session -> this.changes.add(session, actor, target));
    }

    public CompletableFuture<FriendAnswer> accept(Person actor, UUID requester) {
        return run("accept a friend", session -> this.changes.accept(session, actor.id(), requester));
    }

    public CompletableFuture<FriendAnswer> deny(Person actor, UUID requester) {
        return run("deny a friend", session -> this.changes.deny(session, actor.id(), requester));
    }

    /** Takes a request back. */
    public CompletableFuture<FriendAnswer> cancel(Person actor, UUID target) {
        return run("cancel a request", session -> this.changes.cancel(session, actor.id(), target));
    }

    public CompletableFuture<FriendAnswer> remove(Person actor, UUID friend) {
        return run("remove a friend", session -> this.changes.remove(session, actor.id(), friend));
    }

    public CompletableFuture<Void> set(Person player, FriendSetting setting, boolean on) {
        return this.state.change(
                "change a setting",
                session -> {
                    this.changes.set(session, player, setting, on);
                    return null;
                },
                nothing -> true);
    }

    private CompletableFuture<FriendAnswer> run(String action, Function<Session, FriendAnswer> work) {
        return this.state.change(action, work, FriendAnswer::worked);
    }

    // region Come and go, see FriendChanges
    CompletableFuture<Long> arrived(Person player, boolean visible) {
        return this.state.change(
                "tell that a player is here", session -> this.changes.arrived(session, player, visible), left -> true);
    }

    CompletableFuture<Boolean> leaves(UUID player, boolean visible) {
        return this.state.change(
                "save that a player leaves", session -> this.changes.leaves(session, player, visible), known -> false);
    }

    CompletableFuture<Boolean> stayedAway(UUID player) {
        return this.state.change(
                "tell that a player is gone", session -> this.changes.stayedAway(session, player), gone -> gone);
    }
    // endregion
}
