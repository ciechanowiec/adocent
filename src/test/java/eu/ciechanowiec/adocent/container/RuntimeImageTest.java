package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class RuntimeImageTest {

    /*
     * The number of characters a sha256 digest is written with.
     */
    private static final int DIGEST_LENGTH = 64;

    private static final String DIGEST = "0123456789abcdef".repeat(4);

    private static final String REFERENCE = "ghcr.io/ciechanowiec/adocent@sha256:" + DIGEST;

    private static final String LOCAL = "sha256:" + DIGEST;

    @Test
    void acceptsAReferenceNamingTheImageByItsDigest() {
        assertEquals(REFERENCE, new RuntimeImage(REFERENCE).reference());
    }

    /*
     * The installer run from a source repository builds the image on the host and pins the JAR to the
     * image ID Docker reports for it. Nothing but the local image store resolves that reference, which
     * is what a copy of adocent installed before any release has to start.
     */
    @Test
    void acceptsAReferenceNamingAnImageTheLocalStoreResolves() {
        assertEquals(LOCAL, new RuntimeImage(LOCAL).reference());
        assertTrue(RuntimeImage.startable(LOCAL));
    }

    @Test
    void rejectsALocalReferenceCarryingADigestOfTheWrongLength() {
        assertThrows(FailedRunException.class, () -> new RuntimeImage("sha256:0123456789abcdef"));
    }

    @Test
    void rejectsALocalReferenceWrittenInAnythingButLowercaseHexadecimal() {
        String shouted = "sha256:" + DIGEST.toUpperCase(Locale.ROOT);
        assertThrows(FailedRunException.class, () -> new RuntimeImage(shouted));
    }

    /*
     * A local image ID names an image on one host alone, so a registry glued in front of one names
     * neither what a registry would resolve nor what the local store would.
     */
    @Test
    void rejectsALocalReferenceCarryingARegistryOfItsOwn() {
        assertThrows(
            FailedRunException.class, () -> new RuntimeImage("ghcr.io/someone/adocent/" + LOCAL)
        );
    }

    @Test
    void rejectsAReferenceNamingTheImageByATag() {
        assertThrows(
            FailedRunException.class, () -> new RuntimeImage("ghcr.io/ciechanowiec/adocent:1.0.0")
        );
    }

    @Test
    void rejectsAReferenceCarryingNoDigestAtAll() {
        assertThrows(FailedRunException.class, () -> new RuntimeImage("ghcr.io/ciechanowiec/adocent"));
    }

    @Test
    void rejectsAReferenceToAnotherRepository() {
        assertThrows(
            FailedRunException.class,
            () -> new RuntimeImage("ghcr.io/someone/adocent@sha256:" + DIGEST)
        );
    }

    @Test
    void rejectsADigestOfTheWrongLength() {
        assertThrows(
            FailedRunException.class,
            () -> new RuntimeImage("ghcr.io/ciechanowiec/adocent@sha256:0123456789abcdef")
        );
    }

    @Test
    void rejectsADigestWrittenInAnythingButLowercaseHexadecimal() {
        String shouted = "ghcr.io/ciechanowiec/adocent@sha256:" + DIGEST.toUpperCase(Locale.ROOT);
        assertThrows(FailedRunException.class, () -> new RuntimeImage(shouted));
    }

    /*
     * A digest of nothing but zeros is well formed and names nothing, and it is what the build writes
     * into a copy of adocent made outside a release. Reading it as a reference like any other would
     * leave a container command to fail wherever the Docker daemon happens to fail on an image that
     * was never pushed.
     */
    @Test
    void refusesADigestOfNothingButZeros() {
        String placeholder = "ghcr.io/ciechanowiec/adocent@sha256:" + "0".repeat(DIGEST_LENGTH);
        assertFalse(RuntimeImage.startable(placeholder));
        FailedRunException failure = assertThrows(FailedRunException.class, () -> new RuntimeImage(placeholder));
        assertTrue(String.valueOf(failure.getMessage()).contains("with './install.sh' builds"));
    }

    /*
     * The placeholder is one reference rather than one digest. A local image ID is a digest the host
     * that built the image chose nothing about, so refusing every zero digest would refuse an image
     * that exists on the strength of what it happens to be numbered.
     */
    @Test
    void refusesThePlaceholderAloneAndNotEveryDigestShapedLikeIt() {
        assertTrue(RuntimeImage.startable("sha256:" + "0".repeat(DIGEST_LENGTH)));
    }

    @Test
    void namesTheRejectedReferenceInTheDiagnostic() {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new RuntimeImage("adocent:latest")
        );
        assertEquals(
            "The runtime image reference adocent:latest is not of the form "
                + "ghcr.io/ciechanowiec/adocent@sha256:<digest> or sha256:<image ID>",
            failure.getMessage()
        );
    }
}
