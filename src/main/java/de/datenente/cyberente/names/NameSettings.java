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
package de.datenente.cyberente.names;

import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.settings.PlayerSetting;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** The entries of {@code /settings} for the own name. On the player's thread. */
final class NameSettings {

    /** The text field with the own style. */
    private static final String INPUT = "style";

    private final PlayerNames names;
    private final NameDisplay display;
    private final MenuDialogs dialogs;
    private final Messages messages;

    NameSettings(PlayerNames names, NameDisplay display, MenuDialogs dialogs, Messages messages) {
        this.names = names;
        this.display = display;
        this.dialogs = dialogs;
        this.messages = messages;
    }

    PlayerSetting style() {
        return new PlayerSetting(
                this.messages.text("names.menu.style"),
                Material.NAME_TAG,
                this.names::of,
                player -> true,
                this::chooseStyle);
    }

    PlayerSetting party() {
        return new PlayerSetting(
                this.messages.text("names.menu.party"),
                Material.CAKE,
                player -> this.messages.text(choice(player).showsParty() ? "common.on" : "common.off"),
                player -> true,
                (player, reopen) -> {
                    NameChoice before = choice(player);
                    save(player, new NameChoice(before.style(), !before.showsParty()));
                    reopen.run();
                });
    }

    // region Style
    private void chooseStyle(Player player, Runnable back) {
        NameStyle current = choice(player).style();
        String name = player.getName();
        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(styleButton(this.messages.text("names.menu.standard"), Material.PAPER, null, current, back));
        buttons.add(this.dialogs.button(
                this.messages.text("names.menu.own"),
                Material.WRITABLE_BOOK,
                (clicker, view) -> this.typeStyle(clicker, back)));
        for (NamePreset preset : NamePreset.values()) {
            Component label = this.messages.text(
                    "names.menu.preset", preset.getStyle().on(name), this.messages.text(preset.getMessageKey()));
            buttons.add(styleButton(label, preset.getIcon(), preset.getStyle(), current, back));
        }
        List<DialogBody> hint = List.of(DialogBody.plainMessage(this.messages.text("names.menu.hint")));
        this.dialogs.showSubmenu(
                player, "names.menu.style", hint, List.of(), buttons, MenuDialogs.COLUMNS, clicker -> back.run());
    }

    private ActionButton styleButton(
            Component label, Material icon, @Nullable NameStyle style, @Nullable NameStyle current, Runnable back) {
        boolean chosen = style == null ? current == null : style.equals(current);
        return this.dialogs.button(
                chosen ? this.messages.text("settings.chosen", label) : label, icon, (clicker, view) -> {
                    this.saveStyle(clicker, style);
                    back.run();
                });
    }

    private void typeStyle(Player player, Runnable back) {
        NameStyle current = choice(player).style();
        typeStyle(player, current == null ? "" : current.tags(), this.messages.text("names.menu.own-hint"), back);
    }

    private void typeStyle(Player player, String typed, Component info, Runnable back) {
        DialogInput input = DialogInput.text(INPUT, this.messages.text("names.menu.own-input"))
                .width(MenuDialogs.INPUT_WIDTH)
                .maxLength(NameStyle.MAX_LENGTH)
                .initial(typed)
                .build();
        ActionButton save = this.dialogs.button(
                this.messages.text("names.menu.save"),
                Material.LIME_DYE,
                (clicker, view) -> this.takeTyped(clicker, view, back));
        this.dialogs.showSubmenu(
                player,
                "names.menu.own",
                List.of(DialogBody.plainMessage(info)),
                List.of(input),
                List.of(save),
                1,
                clicker -> this.chooseStyle(clicker, back));
    }

    private void takeTyped(Player player, DialogResponseView view, Runnable back) {
        String text = view.getText(INPUT);
        String typed = text == null ? "" : text.strip();
        Optional<NameProblem> problem = useTyped(player, typed);
        if (problem.isEmpty()) {
            back.run();
            return;
        }
        // Bedrock clients can send more than the field takes
        String again = typed.substring(0, Math.min(typed.length(), NameStyle.MAX_LENGTH));
        typeStyle(player, again, this.messages.text(problem.get().getMessageKey()), back);
    }

    /** Takes a style the player has typed, if it is allowed; nothing means the usual look. */
    Optional<NameProblem> useTyped(Player player, String typed) {
        NameStyle style = typed.isEmpty() ? null : new NameStyle(typed);
        Optional<NameProblem> problem = style == null ? Optional.empty() : style.problem(player.getName());
        if (problem.isEmpty()) saveStyle(player, style);
        return problem;
    }

    private void saveStyle(Player player, @Nullable NameStyle style) {
        save(player, new NameChoice(style, choice(player).showsParty()));
        this.messages.send(player, "names.saved", this.names.of(player));
    }
    // endregion

    private NameChoice choice(Player player) {
        return this.names.choice(player.getUniqueId());
    }

    private void save(Player player, NameChoice choice) {
        choice.save(player);
        this.names.remember(player, choice);
        this.display.update(player);
    }
}
