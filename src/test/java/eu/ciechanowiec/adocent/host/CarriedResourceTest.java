package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/*
 * These tests read resources the built JAR really carries, so what they prove about a carried
 * resource is what a run gets rather than what a copy made for the occasion would give.
 */
class CarriedResourceTest {

    private static final String CATALOG = "/reference/built-in-rules.json";

    private static final String ABSENT = "/registry/no-such-resource.json";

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
}
