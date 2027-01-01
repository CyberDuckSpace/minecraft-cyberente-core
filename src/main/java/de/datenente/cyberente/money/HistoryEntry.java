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
package de.datenente.cyberente.money;

import de.datenente.cyberente.modes.PlayMode;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One booking as the player sees it whose history it is.
 *
 * @param incoming whether the player got the money; with the bank it counts what is on the server
 * @param balance of the player afterwards
 * @param onBank what was on the bank afterwards, only for money that went there or came from there
 * @param reason as it is in the log
 * @param server where it was booked
 * @param mode where it was booked, {@code null} for the main mode
 * @param other who got or gave the money, {@code null} for the server
 * @param otherName last known name of {@code other}
 */
record HistoryEntry(
        boolean incoming,
        long amount,
        @Nullable Long balance,
        @Nullable Long onBank,
        String reason,
        String server,
        @Nullable PlayMode mode,
        Instant created,
        @Nullable UUID other,
        @Nullable String otherName) {}
