package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigurationSchemaTest {

    private static final int BUILT_IN_RULES = 200;

    /*
     * The schema requires the version key, so a fixture about anything else declares one. Without it
     * every such fixture would be refused for the missing declaration rather than for what it is about.
     */
    private static final String DECLARED = "version: " + new JarVersion().reported() + "\n";

    @Test
    void declaresEveryBuiltInRuleIdentifier() {
        assertEquals(BUILT_IN_RULES, new ConfigurationSchema().builtInRuleIds().size());
    }

    @Test
    void acceptsTheDefaultConfigurationTheJarWrites() {
        assertDoesNotThrow(
            () -> new ConfigurationSchema().validated(
                new YamlText(defaultConfiguration()).parsed()
            )
        );
    }

    @Test
    void refusesAKeyTheSchemaDoesNotDeclare() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfigurationSchema().validated(new YamlText(DECLARED + "unknownKey: 1\n").parsed())
        );
    }

    @Test
    void refusesALanguageOutsideEnglishAndPolish() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfigurationSchema().validated(
                new YamlText(DECLARED + "languages:\n  de:\n    rules: {}\n").parsed()
            )
        );
    }

    @Test
    void refusesAnUnknownBuiltInRuleIdentifier() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfigurationSchema().validated(
                new YamlText(DECLARED + "rules:\n  Prose.NoSuchRule: off\n").parsed()
            )
        );
    }

    @Test
    void refusesAConfigurationDeclaringNoVersion() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfigurationSchema().validated(new YamlText("rules: {}\n").parsed())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.0", "v1.0.0", "01.0.0", "1.0.0-", "latest", ""})
    void refusesAVersionThatIsNoSemanticVersion(String declared) {
        assertThrows(
            FailedRunException.class,
            () -> new ConfigurationSchema().validated(
                new YamlText("version: \"%s\"%n".formatted(declared)).parsed()
            )
        );
    }

    /*
     * A snapshot is what ongoing work declares, so the schema has to carry it as readily as a release.
     * Whether the declaration matches the running adocent is decided afterwards, by the comparison.
     */
    @ParameterizedTest
    @ValueSource(strings = {"0.0.1-SNAPSHOT", "1.2.3", "10.20.30-rc.1", "1.2.3+build.1"})
    void acceptsAReleaseAndASnapshotAlike(String declared) {
        assertDoesNotThrow(
            () -> new ConfigurationSchema().validated(
                new YamlText("version: %s%n".formatted(declared)).parsed()
            )
        );
    }

    @SneakyThrows
    private static String defaultConfiguration() {
        URL carried = Optional
            .ofNullable(ConfigurationSchemaTest.class.getResource("/initialization/.adocent/adocent.yaml"))
            .orElseThrow();
        try (InputStream source = carried.openStream()) {
            return new String(source.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
