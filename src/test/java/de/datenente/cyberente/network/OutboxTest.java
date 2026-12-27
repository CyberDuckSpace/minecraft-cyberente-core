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
package de.datenente.cyberente.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class OutboxTest {

    private long now;
    private final Outbox outbox = new Outbox(() -> this.now);

    private List<String> next(int limit) {
        return this.outbox.next(limit).stream().map(Outbox.Entry::content).toList();
    }

    @Test
    void linesStayUntilTheyAreSent() {
        this.outbox.add(MessageKind.CHAT, "a");
        this.outbox.add(MessageKind.CHAT, "b");
        this.outbox.add(MessageKind.CHAT, "c");
        assertEquals(List.of("a", "b"), next(2));
        List<Outbox.Entry> first = this.outbox.next(2);
        this.outbox.sent(first);
        assertEquals(List.of("c"), next(2));
        assertEquals(List.of(1L, 2L), first.stream().map(Outbox.Entry::number).toList());
    }

    @Test
    void aFloodIsCut() {
        for (int i = 0; i < Outbox.CAPACITY; i++) assertTrue(this.outbox.add(MessageKind.CHAT, "x"));
        assertFalse(this.outbox.add(MessageKind.CHAT, "x"));
        this.outbox.sent(this.outbox.next(1));
        assertTrue(this.outbox.add(MessageKind.CHAT, "x"));
    }

    @Test
    void oldLinesAreNotSent() {
        this.outbox.add(MessageKind.CHAT, "old");
        this.now += Outbox.MAX_AGE.toNanos() + 1;
        this.outbox.add(MessageKind.CHAT, "new");
        assertEquals(List.of("new"), next(10));
    }
}
