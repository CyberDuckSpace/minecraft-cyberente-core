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

import org.jspecify.annotations.Nullable;

/**
 * What is known about one NPC of {@code /npc}, see {@link NpcsFile}.
 *
 * @param number its short name in the list
 * @param kind id of its {@link NpcKind}, empty if nobody knows it any more
 * @param target empty for kinds without one
 * @param name its own one, null for that of the kind
 * @param skin id of a {@link NpcSkin}, null for the look of the kind
 */
record SavedNpc(
        int number,
        String kind,
        String target,
        @Nullable String name,
        @Nullable String skin,
        NpcPlace place) {

    SavedNpc withKind(String newKind, String newTarget) {
        return new SavedNpc(this.number, newKind, newTarget, this.name, this.skin, this.place);
    }

    SavedNpc withName(@Nullable String newName) {
        return new SavedNpc(this.number, this.kind, this.target, newName, this.skin, this.place);
    }

    SavedNpc withSkin(@Nullable String newSkin) {
        return new SavedNpc(this.number, this.kind, this.target, this.name, newSkin, this.place);
    }

    SavedNpc withPlace(NpcPlace newPlace) {
        return new SavedNpc(this.number, this.kind, this.target, this.name, this.skin, newPlace);
    }

    /** Kind and target like in the command. */
    String job() {
        return (this.kind + " " + this.target).trim();
    }
}
