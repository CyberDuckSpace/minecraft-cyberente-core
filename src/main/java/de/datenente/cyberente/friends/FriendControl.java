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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Network;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * What players do with command and menu: finds out who is meant and tells the player what came out of it. All methods run
 * on the player's thread.
 */
final class FriendControl {

    /** One of {@link FriendActions} with another player. */
    @FunctionalInterface
    interface Action {
        CompletableFuture<FriendAnswer> run(Person actor, UUID other);
    }

    private static final CompletableFuture<Boolean> FAILED = CompletableFuture.completedFuture(false);

    private final Friends friends;
    private final FriendBook book;
    private final FriendActions actions;
    private final FriendLookup lookup;
    private final FriendView view;
    private final Network network;
    private final TaskScheduler scheduler;
    private final Messages messages;

    FriendControl(
            Friends friends,
            FriendBook book,
            FriendActions actions,
            FriendLookup lookup,
            FriendView view,
            Network network,
            TaskScheduler scheduler,
            Messages messages) {
        this.friends = friends;
        this.book = book;
        this.actions = actions;
        this.lookup = lookup;
        this.view = view;
        this.network = network;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** Whether the friends are there; tells the player if not. */
    boolean isReady(Player player) {
        if (this.friends.isReady()) return true;
        this.messages.send(player, "common.database-unavailable");
        return false;
    }

    // region Requests
    CompletableFuture<Boolean> add(Player player, String name) {
        if (!isReady(player)) return FAILED;
        return this.lookup.find(name).exceptionally(failure -> null).thenCompose(target -> {
            if (target == null) {
                this.messages.send(player, "common.database-unavailable");
                return FAILED;
            }
            if (target.isEmpty()) {
                this.messages.send(player, "stats.never-joined", name);
                return FAILED;
            }
            return report(player, target.get().name(), this.actions.add(Person.of(player), target.get()));
        });
    }

    /** @param name null for the newest request */
    CompletableFuture<Boolean> accept(Player player, @Nullable String name) {
        return withRequest(player, name, this.actions::accept);
    }

    /** @param name null for the newest request */
    CompletableFuture<Boolean> deny(Player player, @Nullable String name) {
        return withRequest(player, name, this.actions::deny);
    }

    private CompletableFuture<Boolean> withRequest(Player player, @Nullable String name, Action action) {
        if (!isReady(player)) return FAILED;
        List<Person> requests = this.book.requestsTo(player.getUniqueId());
        if (name != null) return with(player, name, requests, FriendAnswer.NO_REQUEST, action);
        if (requests.isEmpty()) {
            this.messages.send(player, "friend.requests.none");
            return FAILED;
        }
        return run(player, requests.getFirst(), action);
    }

    /** Takes a request back. */
    CompletableFuture<Boolean> cancel(Player player, String name) {
        List<Person> requests = this.book.requestsOf(player.getUniqueId());
        return with(player, name, requests, FriendAnswer.NO_REQUEST, this.actions::cancel);
    }
    // endregion

    CompletableFuture<Boolean> remove(Player player, String name) {
        List<Person> all = this.book.friendsOf(player.getUniqueId());
        return with(player, name, all, FriendAnswer.NOT_FRIENDS, this.actions::remove);
    }

    /** @param otherwise what is said if nobody of {@code candidates} has that name */
    private CompletableFuture<Boolean> with(
            Player player, String name, List<Person> candidates, FriendAnswer otherwise, Action action) {
        if (!isReady(player)) return FAILED;
        Optional<Person> found = find(candidates, name);
        if (found.isPresent()) return run(player, found.get(), action);
        this.messages.send(player, otherwise.messageKey(), name);
        return FAILED;
    }

    /** With somebody the player has clicked on. */
    CompletableFuture<Boolean> run(Player player, Person other, Action action) {
        return report(player, other.name(), action.run(Person.of(player), other.id()));
    }

    private static Optional<Person> find(List<Person> candidates, String name) {
        return candidates.stream()
                .filter(person -> person.name().equalsIgnoreCase(name))
                .findFirst();
    }

    // region Jump
    void jump(Player player, String name) {
        if (!isReady(player)) return;
        find(this.book.friendsOf(player.getUniqueId()), name)
                .ifPresentOrElse(
                        friend -> jump(player, friend),
                        () -> this.messages.send(player, FriendAnswer.NOT_FRIENDS.messageKey(), name));
    }

    /** To the server of the friend, not to him. */
    void jump(Player player, Person friend) {
        // May be an old button
        if (!this.book.areFriends(player.getUniqueId(), friend.id())) {
            this.messages.send(player, FriendAnswer.NOT_FRIENDS.messageKey(), friend.name());
            return;
        }
        // First: that somebody forbids it must not tell that he is there
        Optional<String> server = this.view.serverOf(friend.id());
        if (server.isEmpty()) this.messages.send(player, "friend.jump.offline", friend.name());
        else if (isHere(server.get())) this.messages.send(player, "friend.jump.here", friend.name());
        else if (!allowsJump(friend)) this.messages.send(player, "friend.jump.not-allowed", friend.name());
        else this.network.switchTo(player, server.get());
    }

    boolean allowsJump(Person friend) {
        return this.book.has(friend.id(), FriendSetting.JUMP);
    }

    boolean isHere(String server) {
        return server.equals(this.network.serverName());
    }
    // endregion

    CompletableFuture<Boolean> toggle(Player player, FriendSetting setting) {
        if (!isReady(player)) return FAILED;
        boolean on = !this.book.has(player.getUniqueId(), setting);
        return this.actions.set(Person.of(player), setting, on).handle((nothing, failure) -> {
            if (failure == null) {
                this.messages.send(
                        player,
                        "friend.setting.saved",
                        this.messages.text(setting.messageKey()),
                        this.messages.text(on ? "common.on" : "common.off"));
            } else {
                this.messages.send(player, "common.database-unavailable");
            }
            return failure == null;
        });
    }

    /** @return whether it worked, on a database thread */
    private CompletableFuture<Boolean> report(Player player, String name, CompletableFuture<FriendAnswer> coming) {
        return coming.handle((answer, failure) -> {
            if (failure != null) this.messages.send(player, "common.database-unavailable");
            else this.messages.send(player, answer.messageKey(), name);
            return failure == null && answer.worked();
        });
    }

    /** Runs something for the player when {@code done} has worked. */
    void afterwards(Player player, CompletableFuture<Boolean> done, Runnable next) {
        done.thenAccept(worked -> {
            if (worked) this.scheduler.runOn(player, next, null);
        });
    }
}
