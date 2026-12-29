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
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * The window of our Java mod as {@link AreaStyle}. It is the standard of everyone whose mod can show it, so there is
 * nothing to choose for all menus at once; an area can have it while the others have something else.
 *
 * <p>It is no {@link MenuStyle}: plugins list those in a {@code switch}, and every one of them would need a new case.
 */
public final class ModStyle {

    /** Saved with the player, so it never changes. */
    public static final String ID = "mod";

    /** Only players with the mod see the name, so the mod translates it. */
    public static final ExtraStyle STYLE = new ExtraStyle(
            ID,
            Component.translatable("cyberente_addon.menu.style", "Fenster der Mod"),
            MenuIcon.of(Material.ENDER_EYE),
            ModStyle::isPossible);

    private ModStyle() {}

    /**
     * Whether the player has a mod that knows this version of the messages. An older or newer one listens to another
     * channel, so it gets a dialog. On his thread.
     */
    public static boolean isPossible(Player player) {
        return player.getListeningPluginChannels().contains(ModWindows.CHANNEL)
                && !BedrockPlayers.hasBedrockClient(player);
    }
}
