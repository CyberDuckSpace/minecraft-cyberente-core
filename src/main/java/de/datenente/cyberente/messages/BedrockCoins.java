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
package de.datenente.cyberente.messages;

import de.datenente.cyberente.platform.BedrockPacks;
import de.datenente.cyberente.updater.Version;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** Shows the {@link CoinSymbol} to Bedrock players Geyser gave a pack with its picture. All others keep the name. */
public final class BedrockCoins implements PlayerTexts {

    /** The first pack with the coin in {@code glyph_E2.png}. */
    private static final Version SINCE = Version.of(7, 1, 0);

    private final BedrockPacks packs;

    public BedrockCoins(BedrockPacks packs) {
        this.packs = packs;
    }

    @Override
    public Component shownTo(Player player, Component text) {
        boolean hasCoin = this.packs
                .version(player.getUniqueId(), BedrockPacks.CYBERENTE)
                .filter(version -> version.compareTo(SINCE) >= 0)
                .isPresent();
        return hasCoin ? CoinSymbol.drawn(text) : text;
    }
}
