package eu.ciechanowiec.adocent.host.resource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.security.MessageDigest;
import java.util.HexFormat;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/*
 * These tests read resources the built JAR really carries, so what they prove about a carried
 * resource is what a run gets rather than what a copy made for the occasion would give.
 */
class CarriedResourceTest {

    private static final String CATALOG = "/reference/built-in-rules.json";

    private static final String ABSENT = "/registry/no-such-resource.json";

    private static final String OTHER_DIGEST = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test
    void readsTheBytesTheJarCarries() {
        assertTrue(new CarriedResource(CATALOG).bytes().length > 0);
    }

    @Test
    void readsTheTextTheJarCarries() {
        assertTrue(new CarriedResource(CATALOG).text().startsWith("["));
    }

    @Test
    void reportsAMissingResourceRatherThanReadingNothing() {
        CarriedResource absent = new CarriedResource(ABSENT);
        assertThrows(FailedRunException.class, absent::bytes);
    }

    @Test
    void reportsAMissingResourceWhenItIsReadAsText() {
        CarriedResource absent = new CarriedResource(ABSENT);
        assertThrows(FailedRunException.class, absent::text);
    }

    @Test
    void namesTheMissingResourceInTheDiagnostic() {
        CarriedResource absent = new CarriedResource(ABSENT);
        FailedRunException failure = assertThrows(FailedRunException.class, absent::text);
        assertEquals(
            "The adocent JAR carries no resource %s".formatted(ABSENT), failure.getMessage()
        );
    }

    @Test
    void readsTheBytesThatMatchTheirDigest() {
        CarriedResource catalog = new CarriedResource(CATALOG);
        assertArrayEquals(catalog.bytes(), catalog.verified(digestOf(catalog.bytes())));
    }

    @Test
    void namesBothDigestsWhenTheBytesMatchAnother() {
        CarriedResource catalog = new CarriedResource(CATALOG);
        FailedRunException failure = assertThrows(FailedRunException.class, () -> catalog.verified(OTHER_DIGEST));
        assertEquals(
            "The adocent JAR carries %s with the digest %s rather than %s".formatted(
                CATALOG, digestOf(catalog.bytes()), OTHER_DIGEST
            ),
            failure.getMessage()
        );
    }

    @Test
    void reportsAMissingResourceBeforeAnyDigest() {
        CarriedResource absent = new CarriedResource(ABSENT);
        FailedRunException failure = assertThrows(FailedRunException.class, () -> absent.verified(OTHER_DIGEST));
        assertEquals("The adocent JAR carries no resource %s".formatted(ABSENT), failure.getMessage());
    }

    @SneakyThrows
    private static String digestOf(byte[] bytes) {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
