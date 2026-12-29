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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.platform.BedrockPacks;
import de.datenente.cyberente.updater.Version;
import de.datenente.cyberente.updater.pack.ResourcePackTarget;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BedrockFormsTest {

    private static final Component TITLE = DialogMenu.title(Component.text("Shop"));

    private final AtomicBoolean enabled = new AtomicBoolean();
    private final BedrockPacks packs = mock(BedrockPacks.class);
    private final UUID player = UUID.randomUUID();

    @TempDir
    private Path folder;

    private BedrockForms forms() {
        return new BedrockForms(this.enabled::get, this.packs, this.folder);
    }

    @Test
    void onlyWhoHasThePackGetsTheMarkAndOnlyWhileItIsOn() {
        when(this.packs.version(this.player, BedrockPacks.FORMS)).thenReturn(Optional.of(Version.of(4, 3, 0)));
        BedrockForms forms = forms();
        assertSame(TITLE, forms.title(this.player, TITLE), "off until an admin wants it");

        this.enabled.set(true);
        String marked = PlainTextComponentSerializer.plainText().serialize(forms.title(this.player, TITLE));
        assertEquals("Shop" + BedrockForms.MARK, marked);

        UUID other = UUID.randomUUID();
        when(this.packs.version(other, BedrockPacks.FORMS)).thenReturn(Optional.empty());
        assertSame(TITLE, forms.title(other, TITLE));
    }

    @Test
    void thePackIsOnlyOfferedWhileItIsOnAndThere() throws IOException {
        this.enabled.set(true);
        BedrockForms forms = forms();
        assertTrue(forms.pack().isEmpty());

        Path file = ResourcePackTarget.formsPack(this.folder);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "pack");
        assertEquals(Optional.of(file), forms.pack());

        this.enabled.set(false);
        assertTrue(forms.pack().isEmpty());
    }
}
