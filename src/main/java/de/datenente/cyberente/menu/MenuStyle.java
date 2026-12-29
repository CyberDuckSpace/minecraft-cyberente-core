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

import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.preferences.Setting;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** How a player sees the menus; an area of them can have its own ({@link MenuArea}). On his thread. */
public enum MenuStyle implements AreaStyle {
    /** A window with buttons, on Bedrock a form. */
    DIALOG,
    /** A chest with an item per button. Menus with text fields stay dialogs. */
    CHEST,
    /** A list in the chat with a line to click per button. Menus with text fields stay dialogs. Only on Java. */
    CHAT;

    /** Up to Core 4.3. */
    private static final NamespacedKey OLD_KEY = new NamespacedKey("cyberente", "menu_style");

    private static final Setting<MenuStyle> SETTING = Setting.of("menu_style", DIALOG, MenuStyle::id, MenuStyle::byId)
            .takenFrom(player -> Optional.ofNullable(
                            player.getPersistentDataContainer().get(OLD_KEY, PersistentDataType.STRING))
                    .flatMap(MenuStyle::byId));

    /** The choice for all menus without an area of their own; not set until the player chooses. */
    public static Setting<MenuStyle> setting() {
        return SETTING;
    }

    @Override
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> ids() {
        return Arrays.stream(values()).map(MenuStyle::id).toList();
    }

    public static Optional<MenuStyle> byId(String id) {
        return Arrays.stream(values())
                .filter(style -> style.id().equalsIgnoreCase(id))
                .findFirst();
    }

    /**
     * What the player chose; a dialog if he chose nothing or cannot use it on this device. {@link #standardOf} also
     * knows the window of our mod.
     */
    public static MenuStyle of(Player player) {
        return of(player, DIALOG);
    }

    /**
     * What the player chose.
     *
     * @param usual for Java players who chose nothing; on Bedrock that is a form
     */
    static MenuStyle of(Player player, MenuStyle usual) {
        Optional<MenuStyle> chosen = SETTING.chosen(player);
        if (chosen.isEmpty()) return usual == DIALOG || BedrockPlayers.hasBedrockClient(player) ? DIALOG : usual;
        return chosen.filter(style -> style.isPossible(player)).orElse(DIALOG);
    }

    /**
     * What counts for all menus without an area of their own: the choice of the player, else the window of our mod if
     * he has it, else a dialog.
     */
    public static AreaStyle standardOf(Player player) {
        return standardOf(player, DIALOG);
    }

    static AreaStyle standardOf(Player player, MenuStyle usual) {
        return SETTING.chosen(player).isEmpty() && ModStyle.isPossible(player) ? ModStyle.STYLE : of(player, usual);
    }

    /** Bedrock cannot click in the chat. */
    @Override
    public boolean isPossible(Player player) {
        return this != CHAT || !BedrockPlayers.hasBedrockClient(player);
    }

    /**
     * Only on this server until the next join.
     *
     * @deprecated {@code PlayerSettings#setMenuStyle} saves it for all servers
     */
    @Deprecated
    public void save(Player player) {
        SETTING.saveHere(player, this);
    }

    /** The one after this that the player can use, to switch through all of them. */
    public MenuStyle next(Player player) {
        MenuStyle next = values()[(ordinal() + 1) % values().length];
        return next.isPossible(player) ? next : next.next(player);
    }

    /** Only for CyberEnte up to 3.11.4, which knows two styles. */
    public MenuStyle other() {
        return this == DIALOG ? CHEST : DIALOG;
    }
}
