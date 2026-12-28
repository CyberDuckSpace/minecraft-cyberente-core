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

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** How the name of a server is shown. In the config and in commands it is one word in lower case. */
public final class ServerNames {

    /** The own name has a capital letter in the middle. */
    private static final String OWN_NAME = "CyberEnte";

    private ServerNames() {}

    /** {@code cyberente} is CyberEnte, {@code space} is Space, {@code sky-block} is Sky Block. */
    public static String shown(String server) {
        return Arrays.stream(server.split("[-_ ]+"))
                .filter(word -> !word.isEmpty())
                .map(ServerNames::capital)
                .collect(Collectors.joining(" "));
    }

    private static String capital(String word) {
        if (word.equalsIgnoreCase(OWN_NAME)) return OWN_NAME;
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }
}
