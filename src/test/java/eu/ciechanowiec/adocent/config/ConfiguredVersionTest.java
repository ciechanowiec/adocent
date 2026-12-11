package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/*
 * The declared version against the running one. The running version is handed in wherever the reading
 * is about a version this build is not, because a build carries one version and a reading that could
 * only ever ask about that one would say nothing about the versions a release meets in the field.
 */
class ConfiguredVersionTest {

    private static final String RUNNING = "1.2.3";

    private static final String SNAPSHOT = "1.2.3-SNAPSHOT";

    @Test
    void acceptsTheVersionOfTheRunningAdocent() {
        assertDoesNotThrow(
            () -> new ConfiguredVersion(declaring(new JarVersion().reported())).validated()
        );
    }

    @Test
    void readsTheVersionOfTheRunningAdocentWhenNoneIsHandedIn() {
        assertEquals(
            new JarVersion().reported(), new ConfiguredVersion(declaring(RUNNING)).running()
        );
    }

    @Test
    void refusesAVersionOfAnotherRelease() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfiguredVersion(declaring("2.0.0"), RUNNING).validated()
        );
    }

    /*
     * A snapshot and the release it precedes are different versions, so neither one configures the
     * other. Both directions are read, because a comparison that trimmed the qualifier would let one
     * of them through and a comparison that ignored it would let both.
     */
    @Test
    void acceptsASnapshotDeclaredAgainstThatSnapshot() {
        assertDoesNotThrow(
            () -> new ConfiguredVersion(declaring(SNAPSHOT), SNAPSHOT).validated()
        );
    }

    @Test
    void refusesTheReleaseUnderASnapshotOfIt() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfiguredVersion(declaring(RUNNING), SNAPSHOT).validated()
        );
    }

    @Test
    void refusesASnapshotUnderTheReleaseItPrecedes() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfiguredVersion(declaring(SNAPSHOT), RUNNING).validated()
        );
    }

    @Test
    void namesBothVersionsAndTheKeyToEditOnAMismatch() {
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> new ConfiguredVersion(declaring("2.0.0"), RUNNING).validated()
        );
        String reported = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(reported.contains("2.0.0"), reported);
        assertTrue(reported.contains(RUNNING), reported);
        assertTrue(reported.contains("version"), reported);
        assertTrue(reported.contains(".adocent/adocent.yaml"), reported);
    }

    @Test
    void refusesAConfigurationDeclaringNoVersionAtAll() {
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> new ConfiguredVersion(new YamlText("rules: {}\n").parsed(), RUNNING).validated()
        );
        String reported = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(reported.contains("declares no adocent version"), reported);
        assertTrue(reported.contains(RUNNING), reported);
    }

    private static JsonNode declaring(String version) {
        return new YamlText("version: %s%n".formatted(version)).parsed();
    }
}
