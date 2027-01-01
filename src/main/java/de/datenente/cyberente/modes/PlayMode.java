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
package de.datenente.cyberente.modes;

import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * A part of this server with inventories and purses of its own, such as a minigame. Everything else, for example the bank,
 * friends and settings, is the same in all modes. Worlds belong to a mode through their world group, see {@link PlayModes}.
 *
 * @param id fixed for good, the data is saved with it: {@code a-z}, {@code 0-9} and {@code _}, up to 24
 */
public record PlayMode(String id) {

    /** As long as {@link #id} can be: the key of a group and this fit into a column. */
    public static final int ID_LENGTH = 24;

    /** Between the key of the server and the id. Neither ids nor names of groups have it. */
    public static final String SEPARATOR = "/";

    private static final Pattern ID = Pattern.compile("[a-z0-9_]{1," + ID_LENGTH + "}");

    /** All worlds that are in no other mode. Its data has the keys from before there were modes. */
    public static final PlayMode MAIN = new PlayMode("main");

    public PlayMode {
        if (!isId(id)) throw new IllegalArgumentException(id + " is no id of a mode (a-z, 0-9 and _, up to 24)");
    }

    static boolean isId(@Nullable String id) {
        return id != null && ID.matcher(id).matches();
    }

    /** The mode of a row: {@link #stored()} the other way round. */
    public static PlayMode ofStored(@Nullable String id) {
        return id == null ? MAIN : new PlayMode(id);
    }

    /** For a column: null for the main mode, like all rows from before. */
    public @Nullable String stored() {
        return isMain() ? null : this.id;
    }

    public boolean isMain() {
        return MAIN.id.equals(this.id);
    }

    /** What the keys of this mode end with; nothing for the main mode. */
    public String suffix() {
        return isMain() ? "" : SEPARATOR + this.id;
    }
}
