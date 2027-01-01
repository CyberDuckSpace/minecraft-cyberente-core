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

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Checks the Ed25519 signatures of our releases. The release workflow signs {@link #statement}: the repository, the tag
 * and the whole {@code SHA256SUMS.txt}. So one signature covers all files, and those of an old release or of another
 * repository do not fit.
 */
public final class ReleaseSignatures {

    /** Asset with the signature: lines of key id and base64 signature, one is enough. */
    public static final String FILE_NAME = "SHA256SUMS.txt.sig";

    /** Largest signature file accepted. */
    public static final long MAX_BYTES = 4L * 1024;

    /** The workflows of the repositories of this owner sign. */
    private static final String OWNER = "cyberduckspace/";

    /** First line of what is signed; a new format gets a new number. */
    private static final String FORMAT = "CyberEnte release 1";

    private static final String ALGORITHM = "Ed25519";

    private static final int ID_LENGTH = 16;

    private final Map<String, PublicKey> keys = new HashMap<>();

    /**
     * @param trusted public keys as in {@link ReleaseKeys#TRUSTED}
     * @throws IllegalArgumentException if one is not usable
     */
    public ReleaseSignatures(List<String> trusted) {
        for (String key : trusted) {
            byte[] encoded = Base64.getDecoder().decode(key);
            try {
                this.keys.put(
                        id(encoded), KeyFactory.getInstance(ALGORITHM).generatePublic(new X509EncodedKeySpec(encoded)));
            } catch (GeneralSecurityException ex) {
                throw new IllegalArgumentException("Not an Ed25519 public key: " + key, ex);
            }
        }
    }

    /** The id of a public key: the start of its SHA-256, so it cannot be mixed up. */
    static String id(byte[] encoded) throws GeneralSecurityException {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(encoded);
        return HexFormat.of().formatHex(hash).substring(0, ID_LENGTH);
    }

    /** The status of a release before looking at its signature; {@code null} if it has to be checked. */
    public @Nullable SignatureStatus withoutCheck(String repository) {
        if (!repository.toLowerCase(Locale.ROOT).startsWith(OWNER)) return SignatureStatus.NOT_OURS;
        return this.keys.isEmpty() ? SignatureStatus.NO_KEYS : null;
    }

    /**
     * Checks a signature file.
     *
     * @param tag the tag of the release, e.g. {@code v6.1.0}
     * @param sums the content of {@code SHA256SUMS.txt}
     * @param signatures the content of {@link #FILE_NAME}
     */
    public SignatureStatus check(String repository, String tag, String sums, String signatures) {
        byte[] statement = statement(repository, tag, sums);
        SignatureStatus result = SignatureStatus.UNKNOWN_KEY;
        for (String line : signatures.strip().split("\\R")) {
            String[] parts = line.strip().split("\\s+");
            if (parts.length != 2) {
                result = SignatureStatus.INVALID;
                continue;
            }
            PublicKey key = this.keys.get(parts[0]);
            if (key == null) continue;
            if (verifies(key, statement, parts[1])) return SignatureStatus.VALID;
            result = SignatureStatus.INVALID;
        }
        return result;
    }

    /** What is signed, the same bytes as in {@code release.yaml}. */
    static byte[] statement(String repository, String tag, String sums) {
        String text = FORMAT + "\n" + repository.toLowerCase(Locale.ROOT) + "\n" + tag + "\n" + sums;
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static boolean verifies(PublicKey key, byte[] statement, String signature) {
        try {
            Signature verifier = Signature.getInstance(ALGORITHM);
            verifier.initVerify(key);
            verifier.update(statement);
            return verifier.verify(Base64.getDecoder().decode(signature));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            // Not base64 or not the form of a signature: as wrong as any other
            return false;
        }
    }
}
