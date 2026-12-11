package eu.ciechanowiec.adocent.host.resource;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import org.junit.jupiter.api.Test;

class JarVersionTest {

    private static final String ABSENT = "/host/no-such-version.txt";

    @Test
    void readsTheVersionTheBuildWroteIntoThisCopyOfTheJar() {
        String reported = new JarVersion().reported();
        assertTrue(reported.matches("\\d+\\.\\d+\\.\\d+(-\\S+)?"), reported);
    }

    @Test
    void refusesWhenThisCopyOfTheJarCarriesNoVersionAtAll() {
        JarVersion version = new JarVersion(ABSENT);
        assertThrows(FailedRunException.class, version::reported);
    }
}
