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

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuAnswers;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.MenuInput;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.preferences.SettingStore;
import de.datenente.cyberente.settings.PlayerSetting;
import java.util.Objects;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** The entries of {@code /settings} for the own name. On the player's thread. */
final class NameSettings {

    /** The text field with the own style. */
    private static final String INPUT = "style";

    private final SettingStore store;
    private final PlayerNames names;
    private final NameDisplay display;
    private final Menus menus;
    private final Messages messages;

    NameSettings(SettingStore store, PlayerNames names, NameDisplay display, Menus menus, Messages messages) {
        this.store = store;
        this.names = names;
        this.display = display;
        this.menus = menus;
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
                    this.store.choose(player, NameChoice.PARTY, !NameChoice.PARTY.of(player));
                    reopen.run();
                });
    }

    // region Above the head
    /** On its own, because Minecraft only has one of a few colors there. */
    PlayerSetting headColor() {
        return new PlayerSetting(
                this.messages.text("names.menu.head"),
                Material.PLAYER_HEAD,
                player -> aboveHead(player, choice(player).headColor()),
                player -> true,
                this::chooseHeadColor);
    }

    private Component aboveHead(Player player, @Nullable NamedTextColor color) {
        return color == null
                ? this.messages.text("names.menu.head-like-style")
                : Component.text(player.getName(), color);
    }

    private void chooseHeadColor(Player player, Runnable back) {
        NamedTextColor current = choice(player).headColor();
        Menu.Builder menu = Menu.list(this.messages.text("names.menu.head"))
                .text(this.messages.text("names.menu.head-hint"))
                .back(clicker -> back.run());
        menu.button(headButton(aboveHead(player, null), Material.PAPER, null, current, back));
        for (NamePreset preset : NamePreset.values()) {
            preset.color().ifPresent(color -> {
                Component label = this.messages.text(
                        "names.menu.preset", aboveHead(player, color), this.messages.text(preset.getMessageKey()));
                menu.button(headButton(label, preset.getIcon(), color, current, back));
            });
        }
        this.menus.show(player, menu.build());
    }

    private MenuEntry headButton(
            Component label,
            Material icon,
            @Nullable NamedTextColor color,
            @Nullable NamedTextColor current,
            Runnable back) {
        return MenuEntry.of(label, icon, clicker -> {
                    if (color == null) this.store.reset(clicker, NameChoice.HEAD_COLOR);
                    else this.store.choose(clicker, NameChoice.HEAD_COLOR, color.toString());
                    this.messages.send(clicker, "names.head-saved", aboveHead(clicker, color));
                    back.run();
                })
                .withChosen(Objects.equals(color, current));
    }
    // endregion

    // region Style
    private void chooseStyle(Player player, Runnable back) {
        NameStyle current = choice(player).style();
        String name = player.getName();
        Menu.Builder menu = Menu.list(this.messages.text("names.menu.style"))
                .text(this.messages.text("names.menu.style-hint"))
                .back(clicker -> back.run());
        menu.button(styleButton(this.messages.text("names.menu.standard"), Material.PAPER, null, current, back));
        menu.button(MenuEntry.of(
                this.messages.text("names.menu.own"),
                Material.WRITABLE_BOOK,
                clicker -> this.typeStyle(clicker, back)));
        for (NamePreset preset : NamePreset.values()) {
            Component label = this.messages.text(
                    "names.menu.preset", preset.getStyle().on(name), this.messages.text(preset.getMessageKey()));
            menu.button(styleButton(label, preset.getIcon(), preset.getStyle(), current, back));
        }
        this.menus.show(player, menu.build());
    }

    private MenuEntry styleButton(
            Component label, Material icon, @Nullable NameStyle style, @Nullable NameStyle current, Runnable back) {
        boolean chosen = style == null ? current == null : style.equals(current);
        return MenuEntry.of(label, icon, clicker -> {
                    this.saveStyle(clicker, style);
                    back.run();
                })
                .withChosen(chosen);
    }

    private void typeStyle(Player player, Runnable back) {
        NameStyle current = choice(player).style();
        typeStyle(player, current == null ? "" : current.tags(), this.messages.text("names.menu.own-hint"), back);
    }

    private void typeStyle(Player player, String typed, Component info, Runnable back) {
        this.menus.show(
                player,
                Menu.list(this.messages.text("names.menu.own"))
                        .text(info)
                        .input(new MenuInput.Text(
                                INPUT, this.messages.text("names.menu.own-input"), typed, NameStyle.MAX_LENGTH))
                        .button(MenuEntry.withAnswers(
                                this.messages.text("names.menu.save"),
                                Material.LIME_DYE,
                                (clicker, answers) -> this.takeTyped(clicker, answers, back)))
                        .oneColumn()
                        .back(clicker -> this.chooseStyle(clicker, back))
                        .build());
    }

    private void takeTyped(Player player, MenuAnswers answers, Runnable back) {
        String typed = answers.text(INPUT).orElse("").strip();
        Optional<NameProblem> problem = useTyped(player, typed);
        if (problem.isEmpty()) {
            back.run();
            return;
        }
        typeStyle(player, typed, this.messages.text(problem.get().getMessageKey()), back);
    }

    /** Takes a style the player has typed, if it is allowed; nothing means the usual look. */
    Optional<NameProblem> useTyped(Player player, String typed) {
        NameStyle style = typed.isEmpty() ? null : new NameStyle(typed);
        Optional<NameProblem> problem = style == null ? Optional.empty() : style.problem(player.getName());
        if (problem.isEmpty()) saveStyle(player, style);
        return problem;
    }

    private void saveStyle(Player player, @Nullable NameStyle style) {
        if (style == null) this.store.reset(player, NameChoice.STYLE);
        else this.store.choose(player, NameChoice.STYLE, style.tags());
        this.messages.send(player, "names.saved", this.names.of(player));
    }
    // endregion

    private NameChoice choice(Player player) {
        return this.names.choice(player.getUniqueId());
    }

    /** After a change, here or on another server. */
    void update(Player player) {
        this.names.remember(player, NameChoice.load(player));
        this.display.update(player);
    }
}
