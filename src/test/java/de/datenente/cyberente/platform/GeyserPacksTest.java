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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.updater.Version;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.connection.GeyserConnection;
import org.geysermc.geyser.api.event.bedrock.SessionLoadResourcePacksEvent;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.api.pack.option.ResourcePackOption;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

class GeyserPacksTest {

    private static final Logger QUIET = Logger.getLogger(GeyserPacksTest.class.getName());

    private final UUID player = UUID.randomUUID();
    private final GeyserConnection connection = mock(GeyserConnection.class);
    private final List<ResourcePack> given = new ArrayList<>();
    private final SessionLoadResourcePacksEvent event = mock(SessionLoadResourcePacksEvent.class);
    private final GeyserApi api = mock(GeyserApi.class);
    private final ResourcePack forms = pack(BedrockPacks.FORMS, 4, 3, 0);

    private MockedStatic<GeyserApi> geyser;
    private MockedStatic<PackCodec> codecs;
    private MockedStatic<ResourcePack> packs;

    @TempDir
    private Path folder;

    @BeforeEach
    void setUp() {
        QUIET.setLevel(Level.OFF);
        this.geyser = mockStatic(GeyserApi.class);
        this.codecs = mockStatic(PackCodec.class);
        this.packs = mockStatic(ResourcePack.class);
        this.geyser.when(GeyserApi::api).thenReturn(this.api);
        this.packs.when(() -> ResourcePack.create(any())).thenReturn(this.forms);
        when(this.api.connectionByUuid(this.player)).thenReturn(this.connection);
        when(this.event.connection()).thenReturn(this.connection);
        when(this.event.resourcePacks()).thenAnswer(call -> List.copyOf(this.given));
        doAnswer(call -> {
                    this.given.add(call.getArgument(0));
                    return null;
                })
                .when(this.event)
                .register(any(), any(ResourcePackOption[].class));
        this.given.add(pack(BedrockPacks.CYBERENTE, 4, 2, 0));
    }

    @AfterEach
    void tearDown() {
        this.packs.close();
        this.codecs.close();
        this.geyser.close();
    }

    private static ResourcePack pack(UUID id, int major, int minor, int patch) {
        ResourcePack pack = mock(ResourcePack.class, RETURNS_DEEP_STUBS);
        when(pack.manifest().header().uuid()).thenReturn(id);
        when(pack.manifest().header().version().major()).thenReturn(major);
        when(pack.manifest().header().version().minor()).thenReturn(minor);
        when(pack.manifest().header().version().patch()).thenReturn(patch);
        return pack;
    }

    private GeyserPacks withFile() throws IOException {
        Path file = Files.writeString(this.folder.resolve("forms.mcpack"), "pack");
        return new GeyserPacks(QUIET, () -> Optional.of(file));
    }

    @Test
    void switchedOffNobodyGetsThePackForForms() {
        GeyserPacks known = new GeyserPacks(QUIET, Optional::empty);
        known.onJoin(this.event);
        verify(this.event, never()).register(any(), any(ResourcePackOption[].class));
        assertEquals(Optional.of(Version.of(4, 2, 0)), known.version(this.player, BedrockPacks.CYBERENTE));
        assertEquals(Optional.empty(), known.version(this.player, BedrockPacks.FORMS));
        assertEquals(Optional.empty(), known.version(UUID.randomUUID(), BedrockPacks.CYBERENTE));
    }

    @Test
    void switchedOnWhoJoinsGetsIt() throws IOException {
        GeyserPacks known = withFile();
        known.onJoin(this.event);
        assertEquals(Optional.of(Version.of(4, 3, 0)), known.version(this.player, BedrockPacks.FORMS));
        // Already there, for example from the folder of Geyser
        known.onJoin(this.event);
        verify(this.event, times(1)).register(any(), any(ResourcePackOption[].class));
    }

    /** Geyser would throw the player out. */
    @Test
    void noErrorReachesGeyser() throws IOException {
        this.packs.when(() -> ResourcePack.create(any())).thenThrow(new NoSuchMethodError("another Geyser"));
        GeyserPacks known = withFile();
        known.onJoin(this.event);
        assertEquals(Optional.empty(), known.version(this.player, BedrockPacks.FORMS));
        assertEquals(Optional.of(Version.of(4, 2, 0)), known.version(this.player, BedrockPacks.CYBERENTE));

        when(this.event.resourcePacks()).thenThrow(new IllegalStateException("broken"));
        known.onJoin(this.event);
    }
}
