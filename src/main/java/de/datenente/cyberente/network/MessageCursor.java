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
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.LongSupplier;

/**
 * Remembers which messages were read. The highest id alone is not enough: the database hands out ids when a message is
 * written, but shows it when its transaction ends, so id 6 can be visible before id 5. Skipped ids are asked for again
 * for a while; ids of failed writes never come. Not thread-safe.
 */
public final class MessageCursor {

    /** Longer than a write can take: the connection of the writer gives up after 30 seconds. */
    static final Duration GAP_LIFETIME = Duration.ofSeconds(60);

    /** Only after a jump of the counter there are more; then the oldest are given up. */
    static final int MAX_GAPS = 1000;

    private final LongSupplier nanoTime;
    private final NavigableMap<Long, Long> gaps = new TreeMap<>();
    private long last;

    /** @param last highest id at the start, everything up to it is old */
    public MessageCursor(long last, LongSupplier nanoTime) {
        this.last = last;
        this.nanoTime = nanoTime;
    }

    /** All higher ids are new. */
    public long last() {
        return this.last;
    }

    /** Lower ids that may still appear. */
    public Set<Long> gaps() {
        long now = this.nanoTime.getAsLong();
        this.gaps.values().removeIf(since -> now - since > GAP_LIFETIME.toNanos());
        return this.gaps.keySet();
    }

    /** @return true if the message is read for the first time. Ids above {@link #last} must come in ascending order. */
    public boolean read(long id) {
        if (id <= this.last) return this.gaps.remove(id) != null;
        long now = this.nanoTime.getAsLong();
        for (long gap = Math.max(this.last + 1, id - MAX_GAPS); gap < id; gap++) this.gaps.put(gap, now);
        while (this.gaps.size() > MAX_GAPS) this.gaps.pollFirstEntry();
        this.last = id;
        return true;
    }
}
