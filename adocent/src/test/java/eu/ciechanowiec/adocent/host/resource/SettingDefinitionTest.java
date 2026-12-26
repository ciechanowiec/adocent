package eu.ciechanowiec.adocent.host.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.JsonNodeException;
import tools.jackson.databind.json.JsonMapper;

/*
 * The definition of a setting is read out of the carried configuration schema, so each answer is compared
 * with the same schema read independently, along the path the schema itself spells out.
 */
class SettingDefinitionTest {

    private static final JsonNode PROPERTIES = JsonMapper.shared().readTree(
        new CarriedResource("/reference/adocent.schema.json").text()
    ).get("properties");

    private static final String CONVERT = "convert";

    private static final String LANGUAGE = "defaultLanguage";

    private static final String GUIDELINES = "guidelines";

    @Test
    void readsTheDefaultOfATopLevelSettingFromTheSchema() {
        assertEquals(PROPERTIES.get(LANGUAGE).get("default"), new SettingDefinition(LANGUAGE).defaultValue());
        assertEquals("en", new SettingDefinition(LANGUAGE).defaultValue().asString());
    }

    @Test
    void readsTheDefaultOfANestedSettingFromTheSchema() {
        JsonNode convert = PROPERTIES.get(CONVERT).get("properties");
        assertEquals(
            convert.get("footnotes").get("default"), new SettingDefinition(CONVERT, "footnotes").defaultValue()
        );
        assertEquals(
            convert.get("includeAbout").get("default"), new SettingDefinition(CONVERT, "includeAbout").defaultValue()
        );
        assertEquals("floating", new SettingDefinition(CONVERT, "footnotes").defaultValue().asString());
        assertFalse(new SettingDefinition(CONVERT, "includeAbout").defaultValue().asBoolean());
    }

    @Test
    void givesTheWholeDefinitionOfASetting() {
        assertEquals(PROPERTIES.get(GUIDELINES), new SettingDefinition(GUIDELINES).schema());
        assertEquals("[\"en\"]", new SettingDefinition(GUIDELINES).defaultValue().toString());
    }

    @Test
    void refusesADefaultForASettingTheSchemaDeclaresWithoutOne() {
        SettingDefinition version = new SettingDefinition("version");
        assertThrows(JsonNodeException.class, version::defaultValue);
    }

    @Test
    void refusesASettingTheSchemaDoesNotDeclare() {
        SettingDefinition unknown = new SettingDefinition(CONVERT, "unknown");
        assertThrows(JsonNodeException.class, unknown::schema);
    }
}
