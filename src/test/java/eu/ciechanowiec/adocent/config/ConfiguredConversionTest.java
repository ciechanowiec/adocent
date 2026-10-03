package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.JarVersion;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class ConfiguredConversionTest {

    @ParameterizedTest
    @CsvSource({"'', FLOATING", "'convert: {}', FLOATING", "floating, FLOATING", "end, END"})
    void resolvesFootnotePlacement(String value, FootnotePlacement expected) {
        String yaml = value.isEmpty() || value.contains(":") ? value : "convert:\n  footnotes: " + value;
        JsonNode configuration = new YamlText("version: " + new JarVersion().reported() + "\n" + yaml).parsed();
        new ConfigurationSchema().validated(configuration);
        assertEquals(expected, new ConfiguredConversion(configuration).footnotes());
    }

    @ParameterizedTest
    @ValueSource(strings = {"chapter", "FLOATING", "true", "1", "null", "[]", "{}", "\"\""})
    void refusesUnsupportedFootnotePlacement(String value) {
        JsonNode configuration = new YamlText(
            "version: " + new JarVersion().reported() + "\nconvert:\n  footnotes: " + value
        ).parsed();
        assertThrows(FailedRunException.class, () -> new ConfigurationSchema().validated(configuration));
    }

    @ParameterizedTest
    @CsvSource({"'', false", "'convert: {}', false", "'true', true", "'false', false"})
    void includesAboutOnlyWhenExplicitlyEnabled(String value, boolean expected) {
        String yaml = value.isEmpty() || value.contains(":") ? value : "convert:\n  includeAbout: " + value;
        JsonNode configuration = new YamlText("version: " + new JarVersion().reported() + "\n" + yaml).parsed();
        new ConfigurationSchema().validated(configuration);
        assertEquals(expected, new ConfiguredConversion(configuration).includeAbout());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"true\"", "on", "1", "null", "[]", "{}"})
    void refusesAnIncludeAboutValueThatIsNotABoolean(String value) {
        JsonNode configuration = new YamlText(
            "version: " + new JarVersion().reported() + "\nconvert:\n  includeAbout: " + value
        ).parsed();
        assertThrows(FailedRunException.class, () -> new ConfigurationSchema().validated(configuration));
    }
}
