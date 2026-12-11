package eu.ciechanowiec.adocent.host.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The Ruby runtime is pointed at a directory of the archive that holds the Java libraries the Ruby
 * libraries of a conversion ask for.
 */
class CarriedRubyJarsTest {

    private static final String CLASSLOADER = "uri:classloader:";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "org/snakeyaml/snakeyaml-engine", "org/bouncycastle/bcprov-jdk18on", "org/bouncycastle/bcpkix-jdk18on",
            "org/bouncycastle/bctls-jdk18on", "org/bouncycastle/bcutil-jdk18on"
        }
    )
    void pointsTheRubyRuntimeAtADirectoryHoldingTheLibrariesAConversionAsksFor(String library) {
        CarriedRubyJars.confined();
        String home = System.getProperty(CarriedRubyJars.HOME);
        assertEquals(CarriedRubyJars.CARRIED, home);
        assertEquals("true", System.getProperty(CarriedRubyJars.SKIP_LOCK));
        String directory = home.substring(CLASSLOADER.length()) + "/" + library;
        assertTrue(Optional.ofNullable(CarriedRubyJars.class.getResource(directory)).isPresent(), directory);
    }
}
