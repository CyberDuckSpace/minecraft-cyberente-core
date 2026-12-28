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

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.key.Key;
import org.bukkit.profile.PlayerTextures.SkinModel;
import org.jspecify.annotations.Nullable;

/** The skins of the game, so everybody has them without a download. */
public enum NpcSkin {
    ALEX(SkinModel.SLIM),
    ARI(SkinModel.CLASSIC),
    EFE(SkinModel.SLIM),
    KAI(SkinModel.CLASSIC),
    MAKENA(SkinModel.CLASSIC),
    NOOR(SkinModel.SLIM),
    STEVE(SkinModel.CLASSIC),
    SUNNY(SkinModel.CLASSIC),
    ZURI(SkinModel.CLASSIC);

    private final SkinModel model;

    NpcSkin(SkinModel model) {
        this.model = model;
    }

    /** Its name in commands and in the file. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> ids() {
        return Arrays.stream(values()).map(NpcSkin::id).toList();
    }

    public static Optional<NpcSkin> byId(@Nullable String id) {
        return Arrays.stream(values())
                .filter(skin -> skin.id().equalsIgnoreCase(id))
                .findFirst();
    }

    SkinModel model() {
        return this.model;
    }

    /** Without the folder {@code textures} and the ending. */
    Key texture() {
        String folder = this.model == SkinModel.SLIM ? "slim" : "wide";
        return Key.key("minecraft", "entity/player/" + folder + "/" + id());
    }
}
