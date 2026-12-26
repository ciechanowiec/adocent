package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HostPlatformTest {

    @ParameterizedTest
    @CsvSource({"Mac OS X, aarch64", "Linux, amd64", "Linux, aarch64"})
    void acceptsEveryPlatformTheTextRecognitionRunsOn(String system, String processor) {
        HostPlatform platform = new HostPlatform(system, processor);
        assertDoesNotThrow(platform::verified);
    }

    @ParameterizedTest
    @CsvSource({"Mac OS X, x86_64", "Linux, ppc64le", "Windows 11, amd64"})
    void refusesAnyOtherPlatformByName(String system, String processor) {
        HostPlatform platform = new HostPlatform(system, processor);
        IllegalStateException refused = assertThrows(IllegalStateException.class, platform::verified);
        assertTrue(String.valueOf(refused.getMessage()).endsWith("%s on %s".formatted(system, processor)));
    }
}
