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
package de.datenente.cyberente.platform;

import de.datenente.cyberente.updater.Version;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;

/**
 * Knows which resource packs Geyser gave to a Bedrock player when he joined, so nobody gets to see something his game
 * has no pictures for. Only if Geyser runs on this server; else nobody has any.
 *
 * <p>With {@code force-resource-packs: false} in the configuration of Geyser a player can refuse the packs, and Geyser does
 * not tell.
 */
public final class BedrockPacks {

    /** The pack of CyberEnte for Bedrock, {@code bedrock/manifest.json} of the resource pack. */
    public static final UUID CYBERENTE = UUID.fromString("785e241f-70b9-4d85-b161-f39af1950dbe");

    /** The one for our own look of forms, {@code bedrock-forms/manifest.json} there. */
    public static final UUID FORMS = UUID.fromString("5cbbdf4d-7102-47d2-a0fb-6dd63d858875");

    /** What asks Geyser. */
    @FunctionalInterface
    interface Source {
        Optional<Version> version(UUID player, UUID pack);
    }

    private volatile Source source = (player, pack) -> Optional.empty();

    /**
     * Looks for Geyser; in the first tick, before anybody can join. Never fails.
     *
     * @param forms the file of {@link #FORMS} for players who join from now on, empty if they do not get it; asked on
     *     any thread
     */
    public void start(Plugin plugin, Supplier<Optional<Path>> forms) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled(BedrockPlayers.GEYSER_PLUGIN)) return;
        try {
            this.source = GeyserPacks.listen(plugin, forms);
        } catch (LinkageError | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Geyser does not tell about its packs, it is too old or broken", ex);
        }
    }

    /** The version of this pack the player has got; empty if he has not got it. On any thread. */
    public Optional<Version> version(UUID player, UUID pack) {
        return this.source.version(player, pack);
    }
}
