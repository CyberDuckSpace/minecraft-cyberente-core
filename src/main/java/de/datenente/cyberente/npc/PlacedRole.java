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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.Message;
import java.util.Optional;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** Looks and words of the NPCs in {@link NpcsFile}: those of their kind, changed by what an admin has chosen. */
final class PlacedRole implements NpcRole {

    private final NpcsFile file;
    private final NpcKinds kinds;
    private final Predicate<Player> hidden;
    private final Messages messages;

    /** @param hidden players nobody must see */
    PlacedRole(NpcsFile file, NpcKinds kinds, Predicate<Player> hidden, Messages messages) {
        this.file = file;
        this.kinds = kinds;
        this.hidden = hidden;
        this.messages = messages;
    }

    @Override
    public NpcLook look(String id) {
        return this.file.find(id).map(this::look).orElseGet(this::unknown);
    }

    /** From any thread. */
    NpcLook look(SavedNpc npc) {
        NpcLook usual =
                this.kinds.find(npc.kind()).map(kind -> kind.look(npc.target())).orElseGet(this::unknown);
        @Nullable NpcSkin skin = NpcSkin.byId(npc.skin()).orElse(null);
        Component name = npc.name() == null ? usual.name() : Message.STYLES.deserialize(npc.name());
        // Clothes would hide the skin
        if (skin == null) return new NpcLook(name, usual.description(), usual.color(), usual.skin());
        return new NpcLook(name, usual.description(), null, skin);
    }

    private NpcLook unknown() {
        return new NpcLook(this.messages.text("npc.unknown.name"), this.messages.text("npc.unknown.description"), null);
    }

    @Override
    public Optional<Component> greeting(Player player, String id) {
        return this.file
                .find(id)
                .flatMap(npc -> this.kinds.find(npc.kind()).flatMap(kind -> kind.greeting(player, npc.target())));
    }

    @Override
    public boolean sees(Player player) {
        return !this.hidden.test(player);
    }
}
