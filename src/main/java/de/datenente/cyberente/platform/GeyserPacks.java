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
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.connection.GeyserConnection;
import org.geysermc.geyser.api.event.EventRegistrar;
import org.geysermc.geyser.api.event.bedrock.SessionLoadResourcePacksEvent;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.api.pack.ResourcePackManifest;
import org.geysermc.geyser.api.pack.option.ResourcePackOption;
import org.jspecify.annotations.Nullable;

/** {@link BedrockPacks} with Geyser. Without Geyser this class cannot even be loaded. */
final class GeyserPacks implements BedrockPacks.Source {

    private record Loaded(FileTime changed, ResourcePack pack) {}

    /** Geyser 2.13 has no way to register a pack without them. */
    private static final ResourcePackOption<?>[] NO_OPTIONS = {};

    private final Logger logger;
    private final Supplier<Optional<Path>> forms;

    /** Geyser forgets a connection when the player leaves, and so do we. */
    private final Map<GeyserConnection, Map<UUID, Version>> sent = Collections.synchronizedMap(new WeakHashMap<>());

    private @Nullable Loaded loaded;
    private volatile boolean warned;

    GeyserPacks(Logger logger, Supplier<Optional<Path>> forms) {
        this.logger = logger;
        this.forms = forms;
    }

    static BedrockPacks.Source listen(Plugin plugin, Supplier<Optional<Path>> forms) {
        GeyserPacks packs = new GeyserPacks(plugin.getLogger(), forms);
        GeyserApi.api()
                .eventBus()
                .subscribe(EventRegistrar.of(plugin), SessionLoadResourcePacksEvent.class, packs::onJoin);
        return packs;
    }

    @Override
    public Optional<Version> version(UUID player, UUID pack) {
        try {
            GeyserConnection connection = GeyserApi.api().connectionByUuid(player);
            if (connection == null) return Optional.empty();
            return Optional.ofNullable(
                    this.sent.getOrDefault(connection, Map.of()).get(pack));
        } catch (LinkageError | RuntimeException ex) {
            warnOnce(ex);
            return Optional.empty();
        }
    }

    /** Geyser throws out the player after an error here, so there must be none. */
    void onJoin(SessionLoadResourcePacksEvent event) {
        try {
            addForms(event);
        } catch (LinkageError | RuntimeException ex) {
            warnOnce(ex);
        }
        try {
            remember(event);
        } catch (LinkageError | RuntimeException ex) {
            warnOnce(ex);
        }
    }

    private void addForms(SessionLoadResourcePacksEvent event) {
        Optional<Path> file = this.forms.get();
        // Somebody may have put it into the folder of Geyser
        if (file.isEmpty() || event.resourcePacks().stream().anyMatch(pack -> isForms(pack))) return;
        ResourcePack pack = load(file.get());
        if (isForms(pack)) event.register(pack, NO_OPTIONS);
    }

    private static boolean isForms(ResourcePack pack) {
        return pack.manifest().header().uuid().equals(BedrockPacks.FORMS);
    }

    private void remember(SessionLoadResourcePacksEvent event) {
        Map<UUID, Version> packs = new HashMap<>();
        for (ResourcePack pack : event.resourcePacks()) {
            ResourcePackManifest.Header header = pack.manifest().header();
            ResourcePackManifest.Version version = header.version();
            packs.put(header.uuid(), Version.of(version.major(), version.minor(), version.patch()));
        }
        this.sent.put(event.connection(), Map.copyOf(packs));
    }

    /** Read again only after an update. Players join on different threads. */
    private synchronized ResourcePack load(Path file) {
        try {
            FileTime changed = Files.getLastModifiedTime(file);
            Loaded known = this.loaded;
            if (known == null || !known.changed().equals(changed)) {
                known = new Loaded(changed, ResourcePack.create(PackCodec.path(file)));
                this.loaded = known;
            }
            return known.pack();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private void warnOnce(Throwable cause) {
        if (this.warned) return;
        this.warned = true;
        this.logger.log(
                Level.WARNING,
                "Bedrock players keep the usual look of forms and cars, Geyser or a pack is broken",
                cause);
    }
}
