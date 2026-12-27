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

import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/** The binary format NBT of Minecraft, as far as {@link OldItems} needs it: read a compound, write a compound. */
final class Nbt {

    private static final byte END = 0;
    private static final byte BYTE = 1;
    private static final byte SHORT = 2;
    private static final byte INT = 3;
    private static final byte LONG = 4;
    private static final byte FLOAT = 5;
    private static final byte DOUBLE = 6;
    private static final byte BYTE_ARRAY = 7;
    private static final byte STRING = 8;
    private static final byte LIST = 9;
    private static final byte COMPOUND = 10;
    private static final byte INT_ARRAY = 11;
    private static final byte LONG_ARRAY = 12;

    /** The limit of Minecraft. */
    private static final int MAX_DEPTH = 512;

    private Nbt() {}

    record Tag(byte type, Object value) {
        static Tag of(int value) {
            return new Tag(INT, value);
        }
    }

    /** A list has one type for all values. */
    record TagList(byte type, List<Object> values) {}

    // region Reading
    static Map<String, Tag> read(InputStream input) throws IOException {
        DataInput data = new DataInputStream(input);
        if (data.readByte() != COMPOUND) throw new IOException("NBT has to start with a compound");
        data.readUTF();
        return compound(value(data, COMPOUND, 0));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Tag> compound(Object value) throws IOException {
        if (value instanceof Map<?, ?> compound) return (Map<String, Tag>) compound;
        throw new IOException("Expected a compound");
    }

    private static Object value(DataInput data, byte type, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("NBT is nested too deep");
        return switch (type) {
            case BYTE -> data.readByte();
            case SHORT -> data.readShort();
            case INT -> data.readInt();
            case LONG -> data.readLong();
            case FLOAT -> data.readFloat();
            case DOUBLE -> data.readDouble();
            case STRING -> data.readUTF();
            case BYTE_ARRAY, INT_ARRAY, LONG_ARRAY -> array(data, type);
            case LIST -> list(data, depth);
            case COMPOUND -> entries(data, depth);
            default -> throw new IOException("Unknown NBT type " + type);
        };
    }

    /** Arrays are kept as a list: nothing here looks into them. */
    private static List<Object> array(DataInput data, byte type) throws IOException {
        byte element = elementOf(type);
        int length = length(data);
        List<Object> values = new ArrayList<>();
        for (int i = 0; i < length; i++) values.add(value(data, element, 0));
        return values;
    }

    private static TagList list(DataInput data, int depth) throws IOException {
        byte type = data.readByte();
        int length = length(data);
        if (type == END && length > 0) throw new IOException("A list without a type has values");
        List<Object> values = new ArrayList<>();
        for (int i = 0; i < length; i++) values.add(value(data, type, depth + 1));
        return new TagList(type, values);
    }

    private static Map<String, Tag> entries(DataInput data, int depth) throws IOException {
        Map<String, Tag> compound = new LinkedHashMap<>();
        for (byte type = data.readByte(); type != END; type = data.readByte()) {
            String name = data.readUTF();
            compound.put(name, new Tag(type, value(data, type, depth + 1)));
        }
        return compound;
    }

    private static int length(DataInput data) throws IOException {
        int length = data.readInt();
        if (length < 0) throw new IOException("Negative length in NBT");
        return length;
    }

    private static byte elementOf(byte arrayType) {
        return switch (arrayType) {
            case BYTE_ARRAY -> BYTE;
            case INT_ARRAY -> INT;
            default -> LONG;
        };
    }
    // endregion

    // region Writing
    static byte[] compress(Map<String, Tag> compound) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream data = new DataOutputStream(new GZIPOutputStream(bytes))) {
            data.writeByte(COMPOUND);
            data.writeUTF("");
            write(data, COMPOUND, compound);
        }
        return bytes.toByteArray();
    }

    private static void write(DataOutput data, byte type, Object value) throws IOException {
        switch (type) {
            case BYTE -> data.writeByte((Byte) value);
            case SHORT -> data.writeShort((Short) value);
            case INT -> data.writeInt((Integer) value);
            case LONG -> data.writeLong((Long) value);
            case FLOAT -> data.writeFloat((Float) value);
            case DOUBLE -> data.writeDouble((Double) value);
            case STRING -> data.writeUTF((String) value);
            case BYTE_ARRAY, INT_ARRAY, LONG_ARRAY -> writeAll(data, elementOf(type), (List<?>) value);
            case LIST -> {
                TagList list = (TagList) value;
                data.writeByte(list.type());
                writeAll(data, list.type(), list.values());
            }
            case COMPOUND -> {
                for (Map.Entry<String, Tag> entry : compound(value).entrySet()) {
                    data.writeByte(entry.getValue().type());
                    data.writeUTF(entry.getKey());
                    write(data, entry.getValue().type(), entry.getValue().value());
                }
                data.writeByte(END);
            }
            default -> throw new IOException("Unknown NBT type " + type);
        }
    }

    private static void writeAll(DataOutput data, byte type, List<?> values) throws IOException {
        data.writeInt(values.size());
        for (Object value : values) write(data, type, value);
    }
    // endregion
}
