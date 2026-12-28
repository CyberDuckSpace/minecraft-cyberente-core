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

import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /npc list}: all NPCs of this server, also those in chunks that are not loaded. */
final class NpcList {

    static final int PAGE_SIZE = 8;

    private final NpcsFile file;
    private final PlacedNpcs npcs;
    private final PlacedRole role;
    private final Messages messages;
    private final ChatList list;

    NpcList(NpcsFile file, PlacedNpcs npcs, PlacedRole role, Messages messages) {
        this.file = file;
        this.npcs = npcs;
        this.role = role;
        this.messages = messages;
        this.list = new ChatList(messages);
    }

    /** @param page from 1; one that does not exist becomes the nearest */
    void show(CommandSender receiver, int page) {
        List<Map.Entry<String, SavedNpc>> all = this.file.all();
        if (all.isEmpty()) {
            this.messages.send(receiver, "npc.list.empty");
            return;
        }
        int pages = Math.ceilDiv(all.size(), PAGE_SIZE);
        int shown = Math.clamp(page, 1, pages);
        receiver.sendMessage(this.list.title(this.messages.text("npc.list.title", all.size())));
        all.stream()
                .skip((long) (shown - 1) * PAGE_SIZE)
                .limit(PAGE_SIZE)
                .forEach(entry -> receiver.sendMessage(row(receiver, entry.getKey(), entry.getValue())));
        if (pages > 1) receiver.sendMessage(this.list.pages(shown, pages, number -> "/npc list " + number));
    }

    private Component row(CommandSender receiver, String id, SavedNpc npc) {
        boolean gone = this.npcs.isMissing(id) || npc.place().location().isEmpty();
        String command = gone ? "/npc remove " + npc.number() : "/npc tp " + npc.number();
        Component row = this.messages.text(
                "npc.list.row", npc.number(), this.role.look(npc).name(), job(npc), place(npc.place()));
        boolean noClicks = !(receiver instanceof Player player) || BedrockPlayers.hasBedrockClient(player);
        if (gone) {
            String key = this.npcs.isMissing(id) ? "npc.list.missing" : "npc.list.no-world";
            Component remove = this.messages.text("npc.list.remove");
            Component action = noClicks ? Component.text(command) : clickable(remove, "npc.list.remove-hover", command);
            return row.appendSpace().append(this.messages.text(key, action));
        }
        if (noClicks) return row.appendSpace().append(this.messages.text("npc.list.typed", command));
        return this.list.row(clickable(row, "npc.list.hover", command));
    }

    private Component clickable(Component text, String hoverKey, String command) {
        return text.hoverEvent(HoverEvent.showText(this.messages.text(hoverKey)))
                .clickEvent(ClickEvent.runCommand(command));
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
