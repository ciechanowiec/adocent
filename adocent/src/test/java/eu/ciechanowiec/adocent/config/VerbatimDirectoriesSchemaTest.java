package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class VerbatimDirectoriesSchemaTest {

    private static final String SOURCES = ".adocent/resources/sources";

    private static final String EXPORT = SOURCES + "/export";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "sources: {}", "sources:\n  verbatimDirectories: []", "sources:\n  verbatimDirectories: [" + EXPORT + "]",
            "sources:\n  verbatimDirectories: [" + EXPORT + "/.hidden/..css, " + SOURCES + "/package 2.0]"
        }
    )
    void acceptsDirectoriesBelowTheSources(String entry) {
        assertDoesNotThrow(() -> new ConfigurationSchema().validated(configuration(entry)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "text", "null", "true", "{}", "[1]", "['']", "[" + SOURCES + "]", "[" + SOURCES + "/]",
            "[" + EXPORT + "/]", "[" + SOURCES + "/../visuals]", "[" + SOURCES + "/./export]",
            "[" + SOURCES + "//export]", "[/" + EXPORT + "]", "[.adocent/resources/visuals/export]",
            "[" + EXPORT + ", " + EXPORT + "]"
        }
    )
    void refusesEveryOtherValue(String value) {
        JsonNode configuration = configuration("sources:\n  verbatimDirectories: " + value);
        assertThrows(FailedRunException.class, () -> new ConfigurationSchema().validated(configuration));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sources: []", "sources: null", "sources:\n  verbatim: []"})
    void refusesAnotherShapeOfTheMapping(String entry) {
        assertThrows(FailedRunException.class, () -> new ConfigurationSchema().validated(configuration(entry)));
    }

    private static JsonNode configuration(String entry) {
        return new YamlText("version: " + new JarVersion().reported() + "\n" + entry + "\n").parsed();
    }
}
