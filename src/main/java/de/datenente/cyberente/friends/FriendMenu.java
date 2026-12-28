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

import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.network.Whereabouts;
import de.datenente.cyberente.settings.PlayerSettings;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** {@code /friend} without anything else: friends, requests and settings to click on. On the player's thread. */
final class FriendMenu {

    /** Together with the other buttons it still fits into a chest. */
    private static final int PAGE_SIZE = 27;

    /** Of each kind; those behind them follow when these are answered. */
    private static final int MAX_REQUESTS = 12;

    private static final int MAX_PLAYERS = 35;
    private static final int MAX_NAME_LENGTH = 32;
    private static final String NAME = "name";

    private final FriendBook book;
    private final FriendActions actions;
    private final FriendControl control;
    private final FriendList list;
    private final FriendView view;
    private final Whereabouts whereabouts;
    private final PlayerSettings settings;
    private final MenuDialogs dialogs;
    private final Messages messages;

    FriendMenu(
            FriendBook book,
            FriendActions actions,
            FriendControl control,
            FriendList list,
            FriendView view,
            Whereabouts whereabouts,
            PlayerSettings settings,
            MenuDialogs dialogs,
            Messages messages) {
        this.book = book;
        this.actions = actions;
        this.control = control;
        this.list = list;
        this.view = view;
        this.whereabouts = whereabouts;
        this.settings = settings;
        this.dialogs = dialogs;
        this.messages = messages;
    }

    // region Friends
    void open(Player player) {
        open(player, 0);
    }

    /** @param page from 0 */
    private void open(Player player, int page) {
        if (!this.control.isReady(player)) return;
        UUID id = player.getUniqueId();
        List<Person> friends = this.list.friendsOf(id);
        List<ActionButton> buttons = new ArrayList<>();
        int waiting = this.book.requestsTo(id).size();
        if (waiting > 0 || !this.book.requestsOf(id).isEmpty()) {
            buttons.add(button("friend.menu.requests", Material.WRITABLE_BOOK, waiting, this::openRequests));
        }
        int last = Math.max(0, (friends.size() - 1) / PAGE_SIZE);
        int shown = Math.min(page, last);
        friends.stream()
                .skip((long) shown * PAGE_SIZE)
                .limit(PAGE_SIZE)
                .map(friend -> this.dialogs.button(
                        this.list.describe(friend),
                        Material.PLAYER_HEAD,
                        (clicker, answer) -> this.openFriend(clicker, friend)))
                .forEach(buttons::add);
        if (shown > 0) {
            buttons.add(button("friend.menu.previous", Material.ARROW, "", clicker -> this.open(clicker, shown - 1)));
        }
        if (shown < last) {
            buttons.add(button("friend.menu.next", Material.ARROW, "", clicker -> this.open(clicker, shown + 1)));
        }
        buttons.add(button("friend.menu.add", Material.NAME_TAG, "", this::openAdd));
        if (player.hasPermission(PlayerSettings.PERMISSION)) {
            buttons.add(button(
                    "friend.menu.settings",
                    Material.COMPARATOR,
                    "",
                    clicker -> this.settings.open(clicker, this::open)));
        }
        List<Component> text = friends.isEmpty() ? List.of(this.messages.text("friend.list.none")) : List.of();
        this.dialogs.show(
                player,
                this.messages.text("friend.menu.title"),
                body(text),
                List.of(),
                buttons,
                MenuDialogs.COLUMNS,
                null);
    }

    private void openFriend(Player player, Person friend) {
        if (!this.book.areFriends(player.getUniqueId(), friend.id())) {
            open(player);
            return;
        }
        List<ActionButton> buttons = new ArrayList<>();
        if (this.list.canJump(friend)) {
            buttons.add(button(
                    "friend.menu.jump", Material.ENDER_PEARL, "", clicker -> this.control.jump(clicker, friend)));
        }
        buttons.add(button("friend.menu.remove", Material.BARRIER, "", clicker -> this.confirmRemove(clicker, friend)));
        submenu(player, "friend.menu.title", List.of(this.list.describe(friend)), buttons, this::open);
    }

    private void confirmRemove(Player player, Person friend) {
        List<ActionButton> buttons = List.of(action("friend.menu.remove-now", Material.BARRIER, "", clicker -> {
            return this.control.run(clicker, friend, this.actions::remove);
        }));
        Component question = this.messages.text("friend.menu.remove-question", this.view.name(friend));
        submenu(player, "friend.menu.title", List.of(question), buttons, clicker -> this.openFriend(clicker, friend));
    }
    // endregion

    // region Requests
    private void openRequests(Player player) {
        UUID id = player.getUniqueId();
        List<ActionButton> buttons = new ArrayList<>();
        this.book.requestsTo(id).stream().limit(MAX_REQUESTS).forEach(requester -> {
            Component name = this.view.name(requester);
            buttons.add(action("friend.menu.accept", Material.LIME_DYE, name, clicker -> {
                return this.control.run(clicker, requester, this.actions::accept);
            }));
            buttons.add(action("friend.menu.deny", Material.RED_DYE, name, clicker -> {
                return this.control.run(clicker, requester, this.actions::deny);
            }));
        });
        this.book.requestsOf(id).stream()
                .limit(MAX_REQUESTS)
                .map(target -> action("friend.menu.cancel", Material.GRAY_DYE, this.view.name(target), clicker -> {
                    return this.control.run(clicker, target, this.actions::cancel);
                }))
                .forEach(buttons::add);
        if (buttons.isEmpty()) this.messages.send(player, "friend.requests.none");
        else submenu(player, "friend.requests.title", List.of(), buttons, this::open);
    }

    /** Everybody who can be seen; all others by name. */
    private void openAdd(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(button("friend.menu.type", Material.WRITABLE_BOOK, "", this::typeName));
        addable(player).stream()
                .limit(MAX_PLAYERS)
                .map(name -> action("friend.menu.name", Material.PLAYER_HEAD, name, clicker -> {
                    return this.control.add(clicker, name);
                }))
                .forEach(buttons::add);
        submenu(player, "friend.menu.add", List.of(), buttons, this::open);
    }

    /** Names of those the player can see and who are not his friends yet. */
    List<String> addable(Player player) {
        List<String> known = new ArrayList<>(List.of(player.getName()));
        this.book.friendsOf(player.getUniqueId()).forEach(friend -> known.add(friend.name()));
        this.book.requestsOf(player.getUniqueId()).forEach(target -> known.add(target.name()));
        return this.whereabouts.names().stream()
                .filter(name -> known.stream().noneMatch(name::equalsIgnoreCase))
                .toList();
    }

    private void typeName(Player player) {
        DialogInput input = DialogInput.text(NAME, this.messages.text("friend.menu.type-name"))
                .width(MenuDialogs.INPUT_WIDTH)
                .maxLength(MAX_NAME_LENGTH)
                .build();
        ActionButton send =
                this.dialogs.button(this.messages.text("friend.menu.send"), Material.LIME_DYE, this::addTyped);
        this.dialogs.showSubmenu(player, "friend.menu.add", List.of(), List.of(input), List.of(send), 1, this::openAdd);
    }

    private void addTyped(Player player, @Nullable DialogResponseView answer) {
        String typed = answer == null ? null : answer.getText(NAME);
        if (typed == null || typed.isBlank()) openAdd(player);
        else this.control.afterwards(player, this.control.add(player, typed.strip()), () -> this.open(player));
    }
    // endregion

    /** Shows the friends again when it has worked. */
    private ActionButton action(
            String key, Material icon, Object value, Function<Player, CompletableFuture<Boolean>> run) {
        return button(
                key,
                icon,
                value,
                clicker -> this.control.afterwards(clicker, run.apply(clicker), () -> this.open(clicker)));
    }

    private ActionButton button(String key, Material icon, Object value, Consumer<Player> onClick) {
        return this.dialogs.button(this.messages.text(key, value), icon, (clicker, answer) -> onClick.accept(clicker));
    }

    private void submenu(
            Player player, String titleKey, List<Component> text, List<ActionButton> buttons, Consumer<Player> back) {
        this.dialogs.showSubmenu(player, titleKey, body(text), List.of(), buttons, MenuDialogs.COLUMNS, back);
    }

    private static List<DialogBody> body(List<Component> text) {
        return text.stream().<DialogBody>map(DialogBody::plainMessage).toList();
    }
}
