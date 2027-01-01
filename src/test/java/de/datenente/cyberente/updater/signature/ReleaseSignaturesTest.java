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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.interfaces.EdECPublicKey;
import java.security.spec.NamedParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReleaseSignaturesTest {

    private static final String REPOSITORY = "CyberDuckSpace/minecraft-cyberente-core";
    private static final String TAG = "v6.1.0";
    private static final String SUMS = "a".repeat(64) + "  CyberEnte-Core-paper.jar\n";

    private final TestSigner signer = new TestSigner();
    private final ReleaseSignatures signatures = new ReleaseSignatures(List.of(this.signer.publicKey()));

    private SignatureStatus check(String signature) {
        return this.signatures.check(REPOSITORY, TAG, SUMS, signature);
    }

    @Test
    void ourSignatureIsValid() {
        assertEquals(SignatureStatus.VALID, check(this.signer.sign(REPOSITORY, TAG, SUMS)));
        // updater.json may write the repository in another case
        assertEquals(
                SignatureStatus.VALID,
                this.signatures.check(
                        "cyberduckspace/Minecraft-CyberEnte-Core", TAG, SUMS, this.signer.sign(REPOSITORY, TAG, SUMS)));
    }

    /** Made by the step of {@code release.yaml} with OpenSSL and a key that was thrown away. */
    @Test
    void theSignatureOfTheWorkflowIsValid() {
        ReleaseSignatures workflow =
                new ReleaseSignatures(List.of("MCowBQYDK2VwAyEASNLv/2cUvwVYSAlWyJXMgfdfquIpSECrHIhPqUtffEs="));
        String sums = "fb8ce05502991565de98e3e21d9ab98151c1cd1715b14a3f7c349cba300cb2b9  CyberEnte-Core-paper.jar\n";
        String signature = "fe023f822191d8be GJREaMpQAh+tHUmxah1Tb5wnNuCFvGrr8MNaI6Gq55ojzRKS7u52Zoeb54wSYIgnEXul9adS"
                + "XHT3cGexYgoxDQ==\n";
        assertEquals(SignatureStatus.VALID, workflow.check(REPOSITORY, TAG, sums, signature));
        assertEquals(SignatureStatus.INVALID, workflow.check(REPOSITORY, "v6.1.1", sums, signature));
    }

    @Test
    void changedChecksumsAreInvalid() {
        String changed = "b".repeat(64) + "  CyberEnte-Core-paper.jar\n";
        assertEquals(SignatureStatus.INVALID, check(this.signer.sign(REPOSITORY, TAG, changed)));
    }

    @Test
    void anOldReleaseUnderANewVersionIsInvalid() {
        assertEquals(SignatureStatus.INVALID, check(this.signer.sign(REPOSITORY, "v6.0.0", SUMS)));
    }

    @Test
    void anotherRepositoryOfOursIsInvalid() {
        assertEquals(SignatureStatus.INVALID, check(this.signer.sign("CyberDuckSpace/minecraft-cyberente", TAG, SUMS)));
    }

    @Test
    void aForeignKeyIsUnknownAndCannotTakeOurId() {
        String foreign = new TestSigner().sign(REPOSITORY, TAG, SUMS);
        assertEquals(SignatureStatus.UNKNOWN_KEY, check(foreign));
        String ours = this.signer.sign(REPOSITORY, TAG, SUMS);
        String withOurId = ours.split(" ")[0] + " " + foreign.split(" ")[1];
        assertEquals(SignatureStatus.INVALID, check(withOurId));
    }

    @Test
    void rubbishIsInvalid() {
        String id = this.signer.sign(REPOSITORY, TAG, SUMS).split(" ")[0];
        for (String rubbish : List.of("", "x", id, id + " ???", id + " QUJD", "a b c")) {
            assertEquals(SignatureStatus.INVALID, check(rubbish), rubbish);
        }
    }

    @Test
    void aKeyCanBeReplaced() {
        TestSigner next = new TestSigner();
        ReleaseSignatures both = new ReleaseSignatures(List.of(this.signer.publicKey(), next.publicKey()));
        String old = this.signer.sign(REPOSITORY, TAG, SUMS);
        String fresh = next.sign(REPOSITORY, TAG, SUMS);
        assertEquals(SignatureStatus.VALID, both.check(REPOSITORY, TAG, SUMS, old));
        assertEquals(SignatureStatus.VALID, both.check(REPOSITORY, TAG, SUMS, fresh));
        // A Core that only knows one of them takes a release signed with both
        assertEquals(SignatureStatus.VALID, check(fresh + old));
        ReleaseSignatures later = new ReleaseSignatures(List.of(next.publicKey()));
        assertEquals(SignatureStatus.UNKNOWN_KEY, later.check(REPOSITORY, TAG, SUMS, old));
    }

    @Test
    void onlyOurRepositoriesAreCheckedAndOnlyWithAKey() {
        assertNull(this.signatures.withoutCheck(REPOSITORY));
        assertEquals(SignatureStatus.NOT_OURS, this.signatures.withoutCheck("CyberDuckSpaceX/minecraft-cyberente"));
        assertEquals(SignatureStatus.NO_KEYS, new ReleaseSignatures(List.of()).withoutCheck(REPOSITORY));
    }

    @Test
    void theKeysOfThisCoreAreUsable() throws GeneralSecurityException {
        assertFalse(ReleaseKeys.TRUSTED.isEmpty());
        for (String key : ReleaseKeys.TRUSTED) {
            PublicKey read = KeyFactory.getInstance("Ed25519")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(key)));
            assertEquals(
                    NamedParameterSpec.ED25519.getName(),
                    ((EdECPublicKey) read).getParams().getName());
        }
        assertNull(new ReleaseSignatures(ReleaseKeys.TRUSTED).withoutCheck(REPOSITORY), "nothing is checked");
        assertThrows(IllegalArgumentException.class, () -> new ReleaseSignatures(List.of("PLACEHOLDER")));
    }
}
