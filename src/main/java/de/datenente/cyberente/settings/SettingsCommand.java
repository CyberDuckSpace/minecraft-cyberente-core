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
package de.datenente.cyberente.settings;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.menu.MenuStyle;
import de.datenente.cyberente.menu.ModStyle;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /settings}: the {@link PlayerSettings}; {@code /settings menu <style>} changes the style of menus directly. */
public final class SettingsCommand extends Command implements TreeCommand {

    private static final String MENU = "menu";
    private static final List<String> STYLES =
            Stream.concat(MenuStyle.ids().stream(), Stream.of(ModStyle.ID)).toList();

    private final PlayerSettings settings;
    private final Messages messages;

    public SettingsCommand(PlayerSettings settings, Messages messages) {
        super(
                "settings",
                messages.raw("command.settings.description"),
                messages.raw("command.settings.usage"),
                List.of());
        this.setPermission(PlayerSettings.PERMISSION);
        this.settings = settings;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return true;
        }
        if (args.length == 0) {
            // Commands run on the player's thread
            this.settings.open(player);
            return true;
        }
        if (!args[0].equalsIgnoreCase(MENU) || args.length > 2) {
            this.messages.send(player, "common.usage", this.getUsage());
            return true;
        }
        if (args.length == 1) {
            this.settings.chooseMenuStyle(player);
            return true;
        }
        if (args[1].equalsIgnoreCase(ModStyle.ID)) {
            if (this.settings.useMod(player)) this.settings.open(player);
            return true;
        }
        Optional<MenuStyle> style = MenuStyle.byId(args[1]);
        if (style.isEmpty()) this.messages.send(player, "common.usage", this.getUsage());
        else if (this.settings.setMenuStyle(player, style.get())) this.settings.open(player);
        return true;
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.choices(nodes.literal(MENU), STYLES, null));
    }
}
