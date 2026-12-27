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

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * Lines that wait for the database. Bounded, so a flood or a database that is down cannot fill the memory or the chat of
 * the other servers. Thread-safe.
 */
final class Outbox {

    /** Lines above this are dropped. */
    static final int CAPACITY = 200;

    /** Old chat is worse than none. */
    static final Duration MAX_AGE = Duration.ofSeconds(60);

    /** @param number increases, together with the instance of the server it is unique */
    record Entry(long number, MessageKind kind, String content, long queuedAt) {}

    private final LongSupplier nanoTime;
    private final Deque<Entry> entries = new ArrayDeque<>();
    private long nextNumber = 1;

    Outbox(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    /** @return false if the line was dropped */
    synchronized boolean add(MessageKind kind, String content) {
        if (this.entries.size() >= CAPACITY) return false;
        this.entries.add(new Entry(this.nextNumber++, kind, content, this.nanoTime.getAsLong()));
        return true;
    }

    /** The oldest lines; they stay until {@link #sent}, so a failed write is tried again. */
    synchronized List<Entry> next(int limit) {
        long now = this.nanoTime.getAsLong();
        this.entries.removeIf(entry -> now - entry.queuedAt() > MAX_AGE.toNanos());
        List<Entry> next = new ArrayList<>(Math.min(limit, this.entries.size()));
        for (Entry entry : this.entries) {
            if (next.size() == limit) break;
            next.add(entry);
        }
        return next;
    }

    synchronized void sent(List<Entry> sent) {
        this.entries.removeAll(sent);
    }
}
