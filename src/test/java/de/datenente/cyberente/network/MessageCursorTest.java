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

import java.util.Set;
import org.junit.jupiter.api.Test;

class MessageCursorTest {

    private long now;
    private final MessageCursor cursor = new MessageCursor(10, () -> this.now);

    @Test
    void oldMessagesAreNotReadAgain() {
        assertFalse(this.cursor.read(10));
        assertFalse(this.cursor.read(3));
        assertTrue(this.cursor.read(11));
        assertFalse(this.cursor.read(11));
        assertEquals(11, this.cursor.last());
    }

    @Test
    void aSkippedIdIsReadOnceWhenItAppears() {
        assertTrue(this.cursor.read(13));
        assertEquals(Set.of(11L, 12L), this.cursor.gaps());
        assertTrue(this.cursor.read(12));
        assertFalse(this.cursor.read(12));
        assertEquals(Set.of(11L), this.cursor.gaps());
        assertEquals(13, this.cursor.last());
    }

    @Test
    void gapsOfFailedWritesAreGivenUp() {
        this.cursor.read(12);
        this.now += MessageCursor.GAP_LIFETIME.toNanos();
        assertEquals(Set.of(11L), this.cursor.gaps());
        this.now++;
        assertTrue(this.cursor.gaps().isEmpty());
        assertFalse(this.cursor.read(11));
    }

    @Test
    void aJumpKeepsOnlyTheNewestGaps() {
        this.cursor.read(1_000_000);
        assertEquals(MessageCursor.MAX_GAPS, this.cursor.gaps().size());
        this.cursor.read(1_000_005);
        assertEquals(MessageCursor.MAX_GAPS, this.cursor.gaps().size());
        assertTrue(this.cursor.gaps().contains(1_000_004L));
    }
}
