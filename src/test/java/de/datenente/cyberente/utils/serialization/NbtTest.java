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
package de.datenente.cyberente.utils.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;

class NbtTest {

    private static Map<String, Nbt.Tag> read(byte[] bytes) throws IOException {
        return Nbt.read(new ByteArrayInputStream(bytes));
    }

    @Test
    void everyTypeSurvivesWritingAndReading() throws IOException {
        Map<String, Nbt.Tag> inner = new LinkedHashMap<>();
        inner.put("text", new Nbt.Tag((byte) 8, "\u00e4\u2026"));
        Map<String, Nbt.Tag> root = new LinkedHashMap<>();
        root.put("byte", new Nbt.Tag((byte) 1, (byte) -1));
        root.put("short", new Nbt.Tag((byte) 2, (short) 300));
        root.put("int", Nbt.Tag.of(70_000));
        root.put("long", new Nbt.Tag((byte) 4, Long.MIN_VALUE));
        root.put("float", new Nbt.Tag((byte) 5, 1.5f));
        root.put("double", new Nbt.Tag((byte) 6, 0.1));
        root.put("bytes", new Nbt.Tag((byte) 7, List.of((byte) 1, (byte) 2)));
        root.put("list", new Nbt.Tag((byte) 9, new Nbt.TagList((byte) 10, List.of(inner))));
        root.put("empty", new Nbt.Tag((byte) 9, new Nbt.TagList((byte) 0, List.of())));
        root.put("ints", new Nbt.Tag((byte) 11, List.of(1, 2, 3)));
        root.put("longs", new Nbt.Tag((byte) 12, List.of(4L)));

        byte[] written = Nbt.compress(root);
        assertEquals(root, Nbt.read(new GZIPInputStream(new ByteArrayInputStream(written))));
    }

    @Test
    void brokenDataIsAnIoException() throws IOException {
        assertThrows(IOException.class, () -> read(new byte[0]));
        assertThrows(IOException.class, () -> read(new byte[] {8, 0, 0}));
        assertThrows(IOException.class, () -> read(new byte[] {10, 0, 0, 99, 0, 0}), "unknown type");
        assertThrows(IOException.class, () -> read(new byte[] {10, 0, 0, 7, 0, 0, -1, -1, -1, -1}), "negative length");
    }

    @Test
    void endlessNestingIsAnIoException() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream data = new DataOutputStream(bytes);
        data.writeByte(10);
        data.writeUTF("");
        for (int i = 0; i < 10_000; i++) {
            data.writeByte(10);
            data.writeUTF("");
        }
        assertThrows(IOException.class, () -> read(bytes.toByteArray()));
    }

    @Test
    void textThatIsNoItemArrayIsAnIoException() throws IOException {
        String other = java.util.Base64.getEncoder().encodeToString(Nbt.compress(Map.of("size", Nbt.Tag.of(-1))));
        for (String text : new String[] {"", "%%%", "aXRlbXM=", other}) {
            assertThrows(IOException.class, () -> NbtInventory.itemStackArrayFromBase64(text), text);
        }
        assertThrows(IOException.class, () -> NbtInventory.itemStackArrayFromBase64(null));
    }
}
