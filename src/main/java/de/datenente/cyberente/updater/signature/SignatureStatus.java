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

/** What is known about the signature of a version. */
public enum SignatureStatus {
    /** Signed with a trusted key for exactly this repository, version and these files. */
    VALID("updater.signature.valid"),
    /** This Core has no key to check with ({@link ReleaseKeys}); everything is as without signatures. */
    NO_KEYS("updater.signature.no-keys"),
    /** The source is not signed by us (other plugins). */
    NOT_OURS("updater.signature.not-ours"),
    MISSING("updater.signature.missing"),
    /** Signed with a key this Core does not know. */
    UNKNOWN_KEY("updater.signature.unknown-key"),
    /** Changed, of another repository or version, or a file of the release is not covered. */
    INVALID("updater.signature.invalid");

    private final String messageKey;

    SignatureStatus(String messageKey) {
        this.messageKey = messageKey;
    }

    public String messageKey() {
        return this.messageKey;
    }

    /** True if an entry with {@code requireSignature} may be installed. */
    public boolean isAccepted() {
        return this == VALID || this == NO_KEYS;
    }

    /** True if there should be a good signature, but there is none. */
    public boolean isSuspicious() {
        return this == MISSING || this == UNKNOWN_KEY || this == INVALID;
    }
}
