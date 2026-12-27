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
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.Nullable;

/**
 * Builds and shows dialogs with buttons, for Java and Bedrock players alike (Geyser shows dialogs as forms). The
 * buttons run server callbacks, which hop to the player's entity scheduler.
 *
 * <p>Players who chose {@link MenuStyle#CHEST} get a chest instead, if the menu has no inputs.
 *
 * <p>A plugin that builds on CyberEnte creates its own with its texts; they need the keys {@code menu.back} and
 * {@code menu.empty}.
 */
public final class MenuDialogs {

    /** Button callbacks expire after this time; the menu is built again on every open. */
    static final Duration CALLBACK_LIFETIME = Duration.ofMinutes(10);

    /** Columns of the main menu and of short lists. */
    public static final int COLUMNS = 2;

    /** Width of text inputs and sliders in pixels. */
    public static final int INPUT_WIDTH = 300;

    /** Symbol of a button without an own one, in a chest. */
    static final Material DEFAULT_ICON = Material.PAPER;

    /** What a button does, for menus shown as chest. */
    private record Click(Material icon, BiConsumer<Player, DialogResponseView> onClick) {}

    /** By identity, as long as the button exists. */
    private final Map<ActionButton, Click> clicks = new MapMaker().weakKeys().makeMap();

    final TaskScheduler scheduler;
    final Messages messages;

    public MenuDialogs(TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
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
     * @param icon the item of the button in a chest
     * @param onClick there is only a view if the menu has inputs
     */
    public ActionButton button(Component label, Material icon, BiConsumer<Player, DialogResponseView> onClick) {
        ClickCallback.Options options = ClickCallback.Options.builder()
                .uses(1)
                .lifetime(CALLBACK_LIFETIME)
                .build();
        DialogAction action = DialogAction.customClick(
                (view, audience) -> {
                    if (!(audience instanceof Player player)) return;
                    this.scheduler.runOn(player, () -> onClick.accept(player, view), null);
                },
                options);
        ActionButton button = ActionButton.builder(label).action(action).build();
        this.clicks.put(button, new Click(icon, onClick));
        return button;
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

    /** A dialog with buttons; {@code exit} is the one at the bottom. */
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
        if (inputs.isEmpty()
                && MenuStyle.of(player) == MenuStyle.CHEST
                && showChest(player, title, body, buttons, exit)) {
            return;
        }
        DialogBase base = DialogBase.builder(title).body(body).inputs(inputs).build();
        DialogType type = DialogType.multiAction(buttons)
                .columns(columns)
                .exitAction(exit)
                .build();
        showDialog(player, base, type);
    }

    /** @return false if this menu does not fit into a chest */
    private boolean showChest(
            Player player,
            Component title,
            List<DialogBody> body,
            List<ActionButton> buttons,
            @Nullable ActionButton exit) {
        if (buttons.size() > ChestLayout.MAX_BUTTONS) return false;
        List<ChestMenu.Button> items = new ArrayList<>();
        for (ActionButton button : buttons) {
            Click click = this.clicks.get(button);
            if (click == null) return false;
            items.add(item(button, click));
        }
        List<Component> info = new ArrayList<>();
        for (DialogBody part : body) {
            if (part instanceof PlainMessageDialogBody text) info.add(text.contents());
        }
        Click leave = exit == null ? null : this.clicks.get(exit);
        ChestMenu.Button last = leave == null
                ? new ChestMenu.Button(
                        exit == null ? this.messages.text("menu.close") : exit.label(), Material.BARRIER, closer -> {})
                : item(exit, leave);
        new ChestMenu(this.scheduler, title, info, items, last).open(player);
        return true;
    }

    private static ChestMenu.Button item(ActionButton button, Click click) {
        return new ChestMenu.Button(
                button.label(), click.icon(), player -> click.onClick().accept(player, null));
    }

    public void showDialog(Player player, DialogBase base, DialogType type) {
        Dialog dialog = Dialog.create(builder -> builder.empty().base(base).type(type));
        player.showDialog(dialog);
    }
}
