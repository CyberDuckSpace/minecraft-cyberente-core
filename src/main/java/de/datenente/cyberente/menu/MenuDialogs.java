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
package de.datenente.cyberente.menu;

import com.google.common.collect.MapMaker;
import de.datenente.cyberente.menu.MenuIcons.Viewer;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.ConfirmationType;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.data.dialog.type.MultiActionType;
import io.papermc.paper.registry.data.dialog.type.NoticeType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.Nullable;

/**
 * The one place that shows menus, for all plugins of CyberEnte. A menu is described once, the player decides in
 * {@code /settings} how he sees it ({@link MenuStyle}): as dialog (on Bedrock a form), as chest or as list in the chat.
 *
 * <pre>{@code
 * List<ActionButton> buttons = List.of(
 *         dialogs.button(messages.text(BUY), Material.EMERALD, (player, view) -> buy(player)),
 *         dialogs.button(messages.text(SELL), Material.GOLD_INGOT, (player, view) -> sell(player)));
 * List<DialogBody> info = List.of(DialogBody.plainMessage(messages.text(PRICES)));
 * dialogs.showSubmenu(player, TITLE, info, List.of(), buttons, MenuDialogs.COLUMNS, this::openMainMenu);
 * }</pre>
 *
 * <ul>
 *   <li>Build the menu again on every open, on the player's thread. {@link #show} is for a menu without a way back,
 *       {@link #showSubmenu} for one with.
 *   <li>Make buttons only with {@link #button}. With any other button in the list the menu stays a dialog for everyone;
 *       only {@code exit} may be a plain one that just closes.
 *   <li>Give every button an item, chests show it. The body may only have plain messages, others are left out.
 *   <li>A menu with inputs is always a dialog, as is one with too many buttons for a chest (36) or the chat (40).
 *       Only with inputs a button gets a view; otherwise it may be null.
 *   <li>A click runs on the player's thread and works once, for 10 minutes. The menu is gone after it; to keep it open,
 *       show it again at the end of the click.
 *   <li>In the chat the other buttons are still there after a click. So check on each click whether it is still allowed.
 * </ul>
 *
 * <p>Every plugin creates its own with its texts. The keys {@code menu.back}, {@code menu.close}, {@code menu.empty} and
 * {@code menu.chat.*} are texts of the core.
 */
public final class MenuDialogs {

    /** Button callbacks expire after this time; the menu is built again on every open. */
    static final Duration CALLBACK_LIFETIME = Duration.ofMinutes(10);

    /** Columns of the main menu and of short lists. */
    public static final int COLUMNS = 2;

    /** Width of text inputs and sliders in pixels. */
    public static final int INPUT_WIDTH = 300;

    /** Width of a button in a list with one column; the game takes 150. */
    private static final int WIDE_BUTTON = 240;

    private static final int USUAL_BUTTON = 150;

    /** Symbol of a button without an own one, in a chest. */
    static final Material DEFAULT_ICON = Material.PAPER;

    /** What a button does, for menus shown as chest or in the chat. */
    private record Click(MenuIcon icon, BiConsumer<Player, DialogResponseView> onClick) {}

    /** By identity, as long as the button exists. */
    private final Map<ActionButton, Click> clicks = new MapMaker().weakKeys().makeMap();

    final TaskScheduler scheduler;
    final Messages messages;

    /** The look for players who have not chosen one. */
    private final MenuStyle usual;

    public MenuDialogs(TaskScheduler scheduler, Messages messages) {
        this(scheduler, messages, MenuStyle.DIALOG);
    }

    /** @param usual the look for Java players who have not chosen one in {@code /settings} */
    public MenuDialogs(TaskScheduler scheduler, Messages messages, MenuStyle usual) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.usual = usual;
    }

    /** Handles the clicks in menus shown as chest; to be registered once, by Core. */
    public static Listener chestClicks() {
        return new ChestMenu.Clicks();
    }

    /** Runs a command as the player, with the same checks as typed in the chat. */
    public void run(Player player, String command) {
        player.performCommand(command);
    }

    /** A button whose callback runs on the player's thread; dropped if the player is gone. */
    public ActionButton button(Component label, BiConsumer<Player, DialogResponseView> onClick) {
        return button(label, DEFAULT_ICON, onClick);
    }

    /**
     * @param icon the item of the button in a chest, and the picture in front of its text
     * @param onClick there is only a view if the menu has inputs
     */
    public ActionButton button(Component label, Material icon, BiConsumer<Player, DialogResponseView> onClick) {
        return button(label, MenuIcon.of(icon), onClick);
    }

    /** The same with one of our items, which has its own look: {@code MenuIcon.of(item)}. */
    public ActionButton button(Component label, MenuIcon icon, BiConsumer<Player, DialogResponseView> onClick) {
        DialogAction action = DialogAction.customClick(
                (view, audience) -> {
                    if (!(audience instanceof Player player)) return;
                    this.scheduler.runOn(player, () -> onClick.accept(player, view), null);
                },
                clickOptions());
        ActionButton button = ActionButton.builder(label).action(action).build();
        this.clicks.put(button, new Click(icon, onClick));
        return button;
    }

    static ClickCallback.Options clickOptions() {
        return ClickCallback.Options.builder()
                .uses(1)
                .lifetime(CALLBACK_LIFETIME)
                .build();
    }

    /** A submenu; its back button runs {@code back}. */
    public void showSubmenu(
            Player player,
            String titleKey,
            List<DialogBody> body,
            List<DialogInput> inputs,
            List<ActionButton> buttons,
            int columns,
            Consumer<Player> back) {
        ActionButton exit =
                button(this.messages.text("menu.back"), Material.ARROW, (clicker, view) -> back.accept(clicker));
        show(player, this.messages.text(titleKey), body, inputs, buttons, columns, exit);
    }

    /**
     * A menu in the style of the player; without buttons only a message.
     *
     * @param columns of the dialog
     * @param exit the button at the bottom; null for none (a chest always has one to close it)
     */
    public void show(
            Player player,
            Component title,
            List<DialogBody> body,
            List<DialogInput> inputs,
            List<ActionButton> buttons,
            int columns,
            @Nullable ActionButton exit) {
        if (buttons.isEmpty()) {
            this.messages.send(player, "menu.empty");
            return;
        }
        if (inputs.isEmpty() && showOther(player, title, body, buttons, exit)) return;
        DialogBase base = DialogBase.builder(title).body(body).inputs(inputs).build();
        DialogType type = DialogType.multiAction(buttons)
                .columns(columns)
                .exitAction(exit)
                .build();
        showDialog(player, base, type);
    }

    /** @return false if this menu has to be a dialog */
    private boolean showOther(
            Player player,
            Component title,
            List<DialogBody> body,
            List<ActionButton> buttons,
            @Nullable ActionButton exit) {
        MenuStyle style = MenuStyle.of(player, this.usual);
        if (style == MenuStyle.DIALOG) return false;
        if (buttons.size() > (style == MenuStyle.CHEST ? ChestLayout.MAX_BUTTONS : ChatMenu.MAX_BUTTONS)) return false;
        List<MenuEntry> entries = new ArrayList<>();
        for (ActionButton button : buttons) {
            MenuEntry entry = entry(button);
            if (entry == null) return false;
            entries.add(entry);
        }
        List<Component> info = new ArrayList<>();
        for (DialogBody part : body) {
            if (part instanceof PlainMessageDialogBody text) info.add(text.contents());
        }
        MenuEntry leave = exit == null ? null : entry(exit);
        if (style == MenuStyle.CHAT) {
            // A button that only closes has nothing to do here
            player.sendMessage(
                    new ChatMenu(this.scheduler, this.messages).text(title, info, entries, leave, Viewer.of(player)));
            return true;
        }
        if (leave == null) {
            Component label = exit == null ? this.messages.text("menu.close") : exit.label();
            leave = new MenuEntry(label, MenuIcon.of(Material.BARRIER), closer -> {});
        }
        new ChestMenu(this.scheduler, title, info, entries, leave).open(player);
        return true;
    }

    /** @return null for a button of someone else */
    private @Nullable MenuEntry entry(ActionButton button) {
        Click click = this.clicks.get(button);
        if (click == null) return null;
        return new MenuEntry(
                button.label(), click.icon(), player -> click.onClick().accept(player, null));
    }

    /** Always a dialog, whatever the player chose; for what the other styles cannot show. */
    public void showDialog(Player player, DialogBase base, DialogType type) {
        Viewer viewer = Viewer.of(player);
        DialogBase styled = DialogBase.create(
                base.title().colorIfAbsent(NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                base.externalTitle(),
                base.canCloseWithEscape(),
                base.pause(),
                base.afterAction(),
                base.body(),
                base.inputs());
        DialogType drawn = drawn(type, viewer);
        Dialog dialog = Dialog.create(builder -> builder.empty().base(styled).type(drawn));
        player.showDialog(dialog);
    }

    /** The same buttons with their pictures. */
    private DialogType drawn(DialogType type, Viewer viewer) {
        return switch (type) {
            case MultiActionType menu -> {
                boolean list = menu.columns() == 1;
                List<ActionButton> buttons = menu.actions().stream()
                        .map(button -> drawn(button, viewer, list))
                        .toList();
                ActionButton exit = menu.exitAction();
                yield DialogType.multiAction(buttons, exit == null ? null : drawn(exit, viewer, false), menu.columns());
            }
            case ConfirmationType question ->
                DialogType.confirmation(
                        drawn(question.yesButton(), viewer, false), drawn(question.noButton(), viewer, false));
            case NoticeType notice -> DialogType.notice(drawn(notice.action(), viewer, false));
            default -> type;
        };
    }

    private ActionButton drawn(ActionButton button, Viewer viewer, boolean wide) {
        Click click = this.clicks.get(button);
        MenuIcon icon = click == null ? MenuIcon.of(DEFAULT_ICON) : click.icon();
        // Only closes the menu
        if (button.action() == null) icon = MenuIcon.of(Material.BARRIER);
        int width = wide && button.width() == USUAL_BUTTON ? WIDE_BUTTON : button.width();
        Component label = icon.type() == DEFAULT_ICON && icon.like() == null
                ? button.label()
                : MenuIcons.label(icon, button.label(), viewer);
        return ActionButton.create(label, button.tooltip(), width, button.action());
    }
}
