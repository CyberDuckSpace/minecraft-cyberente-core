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

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.entity.Player;

/** A kind of another plugin that remembers its clicks. */
final class FakeKind implements NpcKind {

    private final String id;
    private final List<String> targets;
    final List<String> clicks = new ArrayList<>();

    FakeKind(String id, String... targets) {
        this.id = id;
        this.targets = List.of(targets);
    }

    @Override
    public String id() {
        return this.id;
    }

    @Override
    public boolean needsTarget() {
        return !this.targets.isEmpty();
    }

    @Override
    public List<String> targets() {
        return this.targets;
    }

    @Override
    public NpcLook look(String target) {
        return new NpcLook(Component.text(this.id + " " + target), Component.text("hint"), Color.AQUA);
    }

    @Override
    public void click(Player player, String target) {
        this.clicks.add(target);
    }
}
