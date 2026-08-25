package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class RuntimeImageTest {

    private static final String DIGEST = "0123456789abcdef".repeat(4);

    private static final String REFERENCE = "ghcr.io/ciechanowiec/adocent@sha256:" + DIGEST;

    @Test
    void acceptsAReferenceNamingTheImageByItsDigest() {
        assertEquals(REFERENCE, new RuntimeImage(REFERENCE).reference());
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

    @Test
    void namesTheRejectedReferenceInTheDiagnostic() {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new RuntimeImage("adocent:latest")
        );
        assertEquals(
            "The runtime image reference adocent:latest is not of the form "
                + "ghcr.io/ciechanowiec/adocent@sha256:<digest>",
            failure.getMessage()
        );
    }
}
