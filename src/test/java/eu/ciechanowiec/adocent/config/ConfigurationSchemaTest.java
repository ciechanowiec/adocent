package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

class ConfigurationSchemaTest {

    private static final int BUILT_IN_RULES = 145;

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
            () -> new ConfigurationSchema().validated(new YamlText("unknownKey: 1\n").parsed())
        );
    }

    @Test
    void refusesALanguageOutsideEnglishAndPolish() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfigurationSchema().validated(
                new YamlText("languages:\n  de:\n    rules: {}\n").parsed()
            )
        );
    }

    @Test
    void refusesAnUnknownBuiltInRuleIdentifier() {
        assertThrows(
            FailedRunException.class,
            () -> new ConfigurationSchema().validated(
                new YamlText("rules:\n  Prose.NoSuchRule: off\n").parsed()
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
