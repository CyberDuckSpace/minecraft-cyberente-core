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

import de.datenente.cyberente.menu.MenuIcons.Viewer;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogBase.DialogAfterAction;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput.OptionEntry;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** A menu as dialog ({@link MenuStyle#DIALOG}); Geyser makes a form of it. */
final class DialogMenu {

    /** Width of inputs and of the text of a page in pixels. */
    static final int WIDE = 300;

    /** Width of a text above buttons; the usual one of the game. */
    private static final int TEXT = 200;

    /** Width of a button in a list with one column; the game takes 150. */
    static final int WIDE_BUTTON = 240;

    static final int USUAL_BUTTON = 150;

    /** Buttons on a page; the window scrolls. */
    static final int PAGE = 40;

    /** A longer hint does not fit on a button. */
    private static final int MAX_BEDROCK_HINT = 90;

    private final TaskScheduler scheduler;

    DialogMenu(TaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    void show(Player player, MenuPage menu) {
        Viewer viewer = Viewer.of(player);
        Component title = title(menu.title());
        DialogBase base = base(
                menu,
                staysOpen(menu, viewer),
                viewer == Viewer.BEDROCK
                        ? BedrockForms.find()
                                .map(forms -> forms.title(player.getUniqueId(), title))
                                .orElse(title)
                        : title);
        DialogType type = type(menu, viewer);
        player.showDialog(Dialog.create(builder -> builder.empty().base(base).type(type)));
    }

    /**
     * A form always closes on a click. Told to keep it, Geyser would show the old one again before the next one comes, and
     * its buttons are used up.
     */
    private static boolean staysOpen(MenuPage menu, Viewer viewer) {
        return menu.staysOpen() && viewer != Viewer.BEDROCK;
    }

    static Component title(Component title) {
        return title.colorIfAbsent(NamedTextColor.GOLD).decorate(TextDecoration.BOLD);
    }

    private static DialogBase base(MenuPage menu, boolean staysOpen, Component title) {
        boolean page = menu.kind() == Menu.Kind.PAGE || menu.kind() == Menu.Kind.TEXT;
        int width = page ? WIDE : TEXT;
        DialogBase.Builder base = DialogBase.builder(title)
                .body(menu.texts().stream()
                        .<DialogBody>map(text -> DialogBody.plainMessage(text, width))
                        .toList())
                .inputs(menu.inputs().stream().map(DialogMenu::input).toList());
        // Only a game that is not paused may keep its window
        if (staysOpen) base.pause(false).afterAction(DialogAfterAction.NONE);
        return base.build();
    }

    private static DialogInput input(MenuInput input) {
        return switch (input) {
            case MenuInput.Text text ->
                DialogInput.text(text.key(), text.label())
                        .width(WIDE)
                        .initial(text.initial())
                        .maxLength(text.maxLength())
                        .build();
            case MenuInput.Choice choice ->
                DialogInput.singleOption(choice.key(), choice.label(), options(choice))
                        .width(WIDE)
                        .build();
            case MenuInput.Range range ->
                DialogInput.numberRange(range.key(), range.label(), range.min(), range.max())
                        .width(WIDE)
                        .step(range.step())
                        .initial(range.initial())
                        .build();
        };
    }

    private static List<OptionEntry> options(MenuInput.Choice choice) {
        return choice.options().stream()
                .map(option -> OptionEntry.create(
                        option.id(), option.label(), option.id().equals(choice.initial())))
                .toList();
    }

    private DialogType type(MenuPage menu, Viewer viewer) {
        MenuEntry exit = menu.exit();
        ActionButton way = exit == null ? null : button(menu, exit, viewer, USUAL_BUTTON);
        int width = menu.columns() == 1 ? WIDE_BUTTON : USUAL_BUTTON;
        List<ActionButton> buttons = Stream.of(menu.tabs(), menu.buttons(), menu.bar())
                .flatMap(List::stream)
                .map(entry -> button(menu, entry, viewer, width))
                .toList();
        return switch (menu.kind()) {
            case LIST -> DialogType.multiAction(buttons, way, menu.columns());
            case PAGE, TEXT -> DialogType.notice(way);
            case QUESTION -> DialogType.confirmation(buttons.getFirst(), buttons.getLast());
        };
    }

    private ActionButton button(MenuPage menu, MenuEntry entry, Viewer viewer, int width) {
        Component label = MenuIcons.drawn(entry.icon(), entry.label(), viewer);
        if (viewer == Viewer.BEDROCK) label = withHint(label, entry.hint());
        return ActionButton.create(label, entry.hint(), width, action(menu, entry, viewer));
    }

    /** There is no mouse to hold over a button of a form, so a short hint is its second line. */
    private static Component withHint(Component label, @Nullable Component hint) {
        if (hint == null) return label;
        String text = PlainTextComponentSerializer.plainText().serialize(hint);
        if (text.length() > MAX_BEDROCK_HINT || text.indexOf('\n') >= 0) return label;
        return Component.textOfChildren(label, Component.newline(), hint);
    }

    /** @return null if the game closes the window by itself */
    private @Nullable DialogAction action(MenuPage menu, MenuEntry entry, Viewer viewer) {
        boolean closes = staysOpen(menu, viewer) && entry == menu.exit();
        if (entry.onlyCloses() && !closes) return null;
        return DialogAction.customClick(
                (view, audience) -> {
                    if (!(audience instanceof Player player)) return;
                    this.scheduler.runOn(
                            player,
                            () -> {
                                if (closes) player.closeDialog();
                                entry.click(player, new Answers(view));
                            },
                            null);
                },
                Menus.clickOptions());
    }

    private record Answers(DialogResponseView view) implements MenuAnswers {

        @Override
        public Optional<String> text(String key) {
            return Optional.ofNullable(this.view.getText(key));
        }

        @Override
        public OptionalDouble number(String key) {
            Float number = this.view.getFloat(key);
            return number == null ? OptionalDouble.empty() : OptionalDouble.of(number);
        }
    }
}
