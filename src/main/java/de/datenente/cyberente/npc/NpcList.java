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
package de.datenente.cyberente.npc;

import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /npc list}: all NPCs of this server, also those in chunks that are not loaded. For players a menu. */
final class NpcList {

    private final NpcsFile file;
    private final PlacedNpcs npcs;
    private final PlacedRole role;
    private final Menus menus;
    private final Messages messages;

    NpcList(NpcsFile file, PlacedNpcs npcs, PlacedRole role, Menus menus, Messages messages) {
        this.file = file;
        this.npcs = npcs;
        this.role = role;
        this.menus = menus;
        this.messages = messages;
    }

    /** On the thread of the receiver. */
    void show(CommandSender receiver) {
        List<Map.Entry<String, SavedNpc>> all = this.file.all();
        if (all.isEmpty()) this.messages.send(receiver, "npc.list.empty");
        else if (receiver instanceof Player player) open(player, all);
        else print(receiver, all);
    }

    private void open(Player player, List<Map.Entry<String, SavedNpc>> all) {
        Menu.Builder menu = Menu.list(this.messages.text("npc.list.title", all.size()))
                .oneColumn()
                .searchable();
        for (Map.Entry<String, SavedNpc> entry : all) menu.button(button(entry.getKey(), entry.getValue()));
        this.menus.show(player, menu.build());
    }

    /** Leads to the NPC, or removes it from the list if it is gone. The command checks what is possible. */
    private MenuEntry button(String id, SavedNpc npc) {
        boolean gone = isGone(id, npc);
        String command = (gone ? "npc remove " : "npc tp ") + npc.number();
        return MenuEntry.of(
                        row(id, npc),
                        gone ? Material.BARRIER : Material.PLAYER_HEAD,
                        clicker -> clicker.performCommand(command))
                .withHint(this.messages.text(gone ? "npc.list.remove-hover" : "npc.list.hover"));
    }

    private void print(CommandSender receiver, List<Map.Entry<String, SavedNpc>> all) {
        receiver.sendMessage(new ChatList(this.messages).title(this.messages.text("npc.list.title", all.size())));
        for (Map.Entry<String, SavedNpc> entry : all) receiver.sendMessage(row(entry.getKey(), entry.getValue()));
    }

    private boolean isGone(String id, SavedNpc npc) {
        return this.npcs.isMissing(id) || npc.place().location().isEmpty();
    }

    private Component row(String id, SavedNpc npc) {
        Component row = this.messages.text(
                "npc.list.row", npc.number(), this.role.look(npc).name(), job(npc), place(npc.place()));
        if (!isGone(id, npc)) return row;
        String key = this.npcs.isMissing(id) ? "npc.list.gone" : "npc.list.world-gone";
        return row.appendSpace().append(this.messages.text(key));
    }

    private Component job(SavedNpc npc) {
        return npc.kind().isEmpty() ? this.messages.text("npc.list.no-kind") : Component.text(npc.job());
    }

    private Component place(NpcPlace place) {
        return Component.text("%s %d %d %d"
                .formatted(
                        place.world(),
                        Math.round(Math.floor(place.x())),
                        Math.round(place.y()),
                        Math.round(Math.floor(place.z()))));
    }
}
