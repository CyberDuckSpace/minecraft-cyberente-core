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
package de.datenente.cyberente.adminmodes;

import com.google.gson.JsonObject;
import de.datenente.cyberente.menu.ModStyle;
import de.datenente.cyberente.menu.ModWindows;
import java.nio.charset.StandardCharsets;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * The glowing frame around the screen in our Java mod. It uses the channel of the menus; a mod that does not know the
 * message ignores it.
 */
record ModFrame(Plugin plugin) {

    /** @param color null takes the frame away */
    void send(Player player, @Nullable TextColor color) {
        if (ModStyle.isPossible(player)) player.sendPluginMessage(this.plugin, ModWindows.CHANNEL, message(color));
    }

    /** All messages of this channel have the number of a menu; this one is about none. */
    static byte[] message(@Nullable TextColor color) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "mode");
        json.addProperty("menu", 0);
        if (color != null) json.addProperty("color", color.asHexString());
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }
}
