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

import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.network.ServerNames;
import de.datenente.cyberente.platform.BedrockPlayers;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;

/** Friends and requests as lists in the chat. On the player's thread. */
final class FriendList {

    private static final int PAGE_SIZE = 10;

    private final FriendBook book;
    private final FriendView view;
    private final FriendControl control;
    private final BedrockPlayers bedrockPlayers;
    private final Messages messages;
    private final ChatList list;

    FriendList(
            FriendBook book, FriendView view, FriendControl control, BedrockPlayers bedrockPlayers, Messages messages) {
        this.book = book;
        this.view = view;
        this.control = control;
        this.bedrockPlayers = bedrockPlayers;
        this.messages = messages;
        this.list = new ChatList(messages);
    }

    /** Those who are online first, then by name. */
    List<Person> friendsOf(UUID player) {
        return this.book.friendsOf(player).stream()
                .sorted(Comparator.comparing(
                        friend -> this.view.serverOf(friend.id()).isEmpty()))
                .toList();
    }

    /** Name with a mark, and the server or that he is offline. */
    Component describe(Person friend) {
        Component name = this.view.name(friend);
        return this.view
                .serverOf(friend.id())
                .map(server -> this.messages.text("friend.list.online", name, ServerNames.shown(server)))
                .orElseGet(() -> this.messages.text("friend.list.offline", name));
    }

    /** Whether the player can follow him to another server. */
    boolean canJump(Person friend) {
        Optional<String> server = this.view.serverOf(friend.id());
        return server.isPresent() && !this.control.isHere(server.get()) && this.control.allowsJump(friend);
    }

    // region Friends
    /** @param page from 1 */
    void showFriends(Player player, int page) {
        if (!this.control.isReady(player)) return;
        List<Person> friends = friendsOf(player.getUniqueId());
        if (friends.isEmpty()) {
            this.messages.send(player, "friend.list.none");
            return;
        }
        long online = friends.stream()
                .filter(friend -> this.view.serverOf(friend.id()).isPresent())
                .count();
        boolean clicks = !this.bedrockPlayers.isBedrock(player);
        show(
                player,
                this.messages.text("friend.list.title", friends.size(), online),
                friends.stream().map(friend -> friendLine(friend, clicks)).toList(),
                page,
                "/friend list ");
    }

    private Component friendLine(Person friend, boolean clicks) {
        Component line = describe(friend);
        if (!clicks || !canJump(friend)) return line;
        return Component.textOfChildren(
                line,
                Component.space(),
                this.messages
                        .text("friend.button.jump")
                        .clickEvent(ClickEvent.runCommand("/friend jump " + friend.name())));
    }
    // endregion

    // region Requests
    /** @param page from 1 */
    void showRequests(Player player, int page) {
        if (!this.control.isReady(player)) return;
        List<Component> lines = new ArrayList<>();
        boolean clicks = !this.bedrockPlayers.isBedrock(player);
        for (Person requester : this.book.requestsTo(player.getUniqueId())) {
            Component line = this.messages.text("friend.requests.from", this.view.name(requester));
            Component buttons = clicks
                    ? FriendDisplay.answers(this.messages, requester.name())
                    : this.messages.text("friend.requests.answer-command", requester.name());
            lines.add(Component.textOfChildren(line, Component.space(), buttons));
        }
        for (Person target : this.book.requestsOf(player.getUniqueId())) {
            Component line = this.messages.text("friend.requests.to", this.view.name(target));
            Component button = clicks
                    ? this.messages
                            .text("friend.button.cancel")
                            .clickEvent(ClickEvent.runCommand("/friend cancel " + target.name()))
                    : this.messages.text("friend.requests.cancel-command", target.name());
            lines.add(Component.textOfChildren(line, Component.space(), button));
        }
        if (lines.isEmpty()) this.messages.send(player, "friend.requests.none");
        else show(player, this.messages.text("friend.requests.title"), lines, page, "/friend requests ");
    }
    // endregion

    private void show(Player player, Component title, List<Component> lines, int page, String command) {
        int pages = (lines.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        int shown = Math.clamp(page, 1, pages);
        player.sendMessage(this.list.title(title));
        lines.stream().skip((long) (shown - 1) * PAGE_SIZE).limit(PAGE_SIZE).forEach(player::sendMessage);
        if (pages > 1) player.sendMessage(this.list.pages(shown, pages, number -> command + number));
    }
}
