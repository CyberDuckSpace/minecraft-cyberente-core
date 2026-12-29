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
package de.datenente.cyberente.menu;

import de.datenente.cyberente.platform.BedrockPacks;
import de.datenente.cyberente.updater.pack.ResourcePackTarget;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;

/**
 * Our own look of forms on Bedrock. A small resource pack draws all forms with {@link #MARK} in their title, the others
 * stay as they are. Only players who have got this pack get the mark.
 */
public final class BedrockForms {

    /** Font styles without a text behind them, so nobody sees it. The same as in {@code generate_bedrock_forms.py} of the pack. */
    static final String MARK = "\u00A7o\u00A7l\u00A7k\u00A7l\u00A7o";

    private final BooleanSupplier enabled;
    private final BedrockPacks packs;
    private final Path file;

    /**
     * @param enabled whether an admin wants it at the moment
     * @param dataFolder that of Core
     */
    public BedrockForms(BooleanSupplier enabled, BedrockPacks packs, Path dataFolder) {
        this.enabled = enabled;
        this.packs = packs;
        this.file = ResourcePackTarget.formsPack(dataFolder);
    }

    /** Once, by Core. */
    public void start(Plugin plugin) {
        plugin.getServer().getServicesManager().register(BedrockForms.class, this, plugin, ServicePriority.Normal);
        this.packs.start(plugin, this::pack);
        warnWithoutPack(plugin.getLogger());
    }

    /** For an admin who wonders why nothing changes. */
    public void warnWithoutPack(Logger logger) {
        if (!this.enabled.getAsBoolean() || pack().isPresent()) return;
        logger.warning("bedrock_forms is on, but " + this.file + " is missing: forms stay as they are");
    }

    /** Empty while Core is not running. */
    static Optional<BedrockForms> find() {
        return Optional.ofNullable(Bukkit.getServicesManager().load(BedrockForms.class));
    }

    /** The pack for those who join now; on any thread. */
    Optional<Path> pack() {
        return this.enabled.getAsBoolean() && Files.isRegularFile(this.file)
                ? Optional.of(this.file)
                : Optional.empty();
    }

    /** The title as this player gets it. The mark has to be the end: a text behind it would be bold and obfuscated. */
    Component title(UUID player, Component title) {
        boolean marked = this.enabled.getAsBoolean()
                && this.packs.version(player, BedrockPacks.FORMS).isPresent();
        return marked ? Component.textOfChildren(title, Component.text(MARK)) : title;
    }
}
