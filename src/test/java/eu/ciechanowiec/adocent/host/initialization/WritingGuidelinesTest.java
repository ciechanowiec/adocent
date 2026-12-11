package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.SettingDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The selection and its default come from the configuration schema, and so does the list of selectable
 * values the refusal names.
 */
class WritingGuidelinesTest {

    @Test
    void selectsTheGuidelinesTheSchemaDeclaresWhenTheFileNamesNone() {
        WritingGuidelines selection = new WritingGuidelines(new YamlText("version: 1.0.0\n").parsed());
        new SettingDefinition("guidelines").defaultValue().valueStream()
            .forEach(language -> assertTrue(selection.includes(language.asString())));
        assertTrue(selection.includes("en"));
        assertFalse(selection.includes("pl"));
    }

    @Test
    void selectsTheGuidelinesTheFileNames() {
        WritingGuidelines selection = new WritingGuidelines(new YamlText("guidelines: [pl]\n").parsed());
        assertTrue(selection.includes("pl"));
        assertFalse(selection.includes("en"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[en, en]", "[de]", "en"})
    void refusesASelectionOutsideTheSchemaNamingEverySelectableValue(String value) {
        FailedRunException refused = assertThrows(
            FailedRunException.class, () -> new WritingGuidelines(new YamlText("guidelines: " + value + "\n").parsed())
        );
        assertEquals(
            "The configuration setting guidelines requires a nonempty list of unique values: en or pl",
            refused.getMessage()
        );
    }
}
