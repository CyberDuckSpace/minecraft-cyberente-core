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
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** Tells the players of this server about their friends, on whatever server something happened. */
final class FriendDisplay {

    /** More names do not fit into a line. */
    private static final int MAX_NAMES = 5;

    private final FriendBook book;
    private final FriendView view;
    private final Function<UUID, @Nullable Player> here;
    private final Predicate<Player> hidden;
    private final BedrockPlayers bedrockPlayers;
    private final TaskScheduler scheduler;
    private final Messages messages;

    /**
     * @param here a player of this server, null if he is not here
     * @param hidden whether others must not see him
     */
    FriendDisplay(
            FriendBook book,
            FriendView view,
            Function<UUID, @Nullable Player> here,
            Predicate<Player> hidden,
            BedrockPlayers bedrockPlayers,
            TaskScheduler scheduler,
            Messages messages) {
        this.book = book;
        this.view = view;
        this.here = here;
        this.hidden = hidden;
        this.bedrockPlayers = bedrockPlayers;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** From any thread; keeps the order. */
    void show(List<FriendEvent> events) {
        if (!events.isEmpty()) this.scheduler.runGlobal(() -> events.forEach(this::show));
    }

    private void show(FriendEvent event) {
        if (event.kind() == null) return;
        switch (event.kind()) {
            case REQUESTED -> reader(event.target()).ifPresent(reader -> tellRequest(reader, event.actor()));
            case ACCEPTED ->
                reader(event.target())
                        .ifPresent(reader -> this.messages.send(reader, "friend.event.accepted", name(event.actor())));
            case ONLINE -> tellFriends(event.actor(), "friend.event.online");
            case OFFLINE -> tellFriends(event.actor(), "friend.event.offline");
            case CHANGED, PLAYER -> {}
        }
    }

    /** Empty if he is not here or does not want to be told. */
    private Optional<Player> reader(@Nullable UUID player) {
        if (player == null || !this.book.has(player, FriendSetting.NOTIFY)) return Optional.empty();
        return Optional.ofNullable(this.here.apply(player));
    }

    private void tellFriends(UUID player, String key) {
        if (!this.book.has(player, FriendSetting.ONLINE)) return;
        Player self = this.here.apply(player);
        // Has hidden in the meantime
        if (self != null && this.hidden.test(self)) return;
        Component text = this.messages.text(key, name(player));
        for (Person friend : this.book.friendsOf(player)) {
            reader(friend.id()).ifPresent(reader -> reader.sendMessage(text));
        }
    }

    private void tellRequest(Player reader, UUID requester) {
        Person person = this.book.person(requester);
        this.messages.send(reader, "friend.event.requested", this.view.name(person));
        if (this.bedrockPlayers.isBedrock(reader)) {
            // Bedrock clients cannot click on chat
            this.messages.send(reader, "friend.event.requested-command", person.name());
        } else {
            reader.sendMessage(answers(this.messages, person.name()));
        }
    }

    /** Two buttons to answer a request in the chat. */
    static Component answers(Messages messages, String requester) {
        // Side by side, not one in the other: the click would be passed on
        return Component.textOfChildren(
                messages.text("friend.button.accept").clickEvent(ClickEvent.runCommand("/friend accept " + requester)),
                Component.space(),
                messages.text("friend.button.deny").clickEvent(ClickEvent.runCommand("/friend deny " + requester)));
    }

    /**
     * After the join: requests from the time the player was away.
     *
     * @param leftAt in microseconds since 1970
     */
    void greet(Player player, long leftAt) {
        if (!this.book.has(player.getUniqueId(), FriendSetting.NOTIFY)) return;
        List<Person> requests = this.book.requestsTo(player.getUniqueId(), leftAt);
        if (requests.isEmpty()) return;
        List<Component> names =
                requests.stream().limit(MAX_NAMES).map(this.view::name).toList();
        Component joined = Component.join(JoinConfiguration.commas(true), names);
        int more = requests.size() - names.size();
        String key = more > 0 ? "friend.event.waiting-more" : "friend.event.waiting";
        player.sendMessage(this.messages.text(key, joined, more).clickEvent(ClickEvent.runCommand("/friend requests")));
    }

    private Component name(UUID player) {
        return this.view.name(this.book.person(player));
    }
}
