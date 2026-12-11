package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GuidelineSchemaTest {

    private static final String VERSION = "version: " + new JarVersion().reported() + "\n";

    @ParameterizedTest
    @ValueSource(strings = {"", "guidelines: [en]", "guidelines: [pl]", "guidelines: [en, pl]", "guidelines: [pl, en]"})
    void acceptsExactlyTheSupportedSelectionsAndOmission(String setting) {
        assertDoesNotThrow(() -> new ConfigurationSchema().validated(new YamlText(VERSION + setting).parsed()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[]", "[en, en]", "[pl, pl]", "[en, pl, en]", "[de]", "[en, de]", "null", "en", "en+pl", "{}",
            "false", "[1]"}
    )
    void refusesEmptyRepeatedUnknownAndIncorrectlyTypedSelections(String value) {
        assertThrows(
            FailedRunException.class,
            () -> new ConfigurationSchema().validated(new YamlText(VERSION + "guidelines: " + value).parsed())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void refusesGuidelineSelectionInsideALanguageOverride(String language) {
        String yaml = VERSION + "languages:\n  " + language + ":\n    guidelines: [" + language + "]\n";
        assertThrows(FailedRunException.class, () -> new ConfigurationSchema().validated(new YamlText(yaml).parsed()));
    }
}
