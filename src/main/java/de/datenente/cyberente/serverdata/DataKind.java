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
package de.datenente.cyberente.serverdata;

import java.util.Arrays;
import java.util.Optional;

/** Kinds of data a server can keep for itself or share with others through a group in {@code network.server.sync}. */
public enum DataKind {
    INVENTORIES("inventories"),
    HOMES("homes"),
    FRIENDS("friends"),
    PARTY("party"),
    SETTINGS("settings"),
    STATS("stats"),
    WALLET("wallet"),
    /** The bank, with auctions, races and payouts of Space. */
    BANK("bank"),
    MISSIONS("missions"),
    /** Flags, storage, chests, freight and vehicles of Space. */
    SPACE("space"),
    WHITELIST("whitelist");

    private final String id;

    DataKind(String id) {
        this.id = id;
    }

    /** Its name in {@code sync}. */
    public String id() {
        return this.id;
    }

    public static Optional<DataKind> byId(String id) {
        return Arrays.stream(values()).filter(kind -> kind.id.equals(id)).findFirst();
    }
}
