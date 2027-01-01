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
package de.datenente.cyberente.updater.signature;

import java.util.List;

/**
 * The public keys whose signatures this Core trusts, the only place for them. Each is the base64 of the public key in
 * DER, as {@code openssl pkey -pubout -outform DER | base64} prints it (starts with {@code MCowBQYDK2VwAyEA}).
 *
 * <p>Releases from before this key have no signature: they only get a warning, unless {@code requireSignature} is on. Empty =
 * signatures are not checked. To replace a key, first release a Core with both, then sign with the new one,
 * then remove the old one.
 */
public final class ReleaseKeys {

    public static final List<String> TRUSTED = List.of("MCowBQYDK2VwAyEA3l0okhvcsNskQHkghFJIMN5psdJM4VCUqRC0QtMv7/c=");

    private ReleaseKeys() {}
}
