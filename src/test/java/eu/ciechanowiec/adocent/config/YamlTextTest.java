package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class YamlTextTest {

    @Test
    void readsUnquotedOnAndOffAsStringsUnderTheCoreSchema() {
        JsonNode parsed = new YamlText("rules:\n  Structure.LoneListItem: on\n  Prose.Repetition: off\n")
            .parsed();
        JsonNode rules = parsed.get("rules");
        assertTrue(rules.get("Structure.LoneListItem").isString());
        assertEquals("on", rules.get("Structure.LoneListItem").asString());
        assertEquals("off", rules.get("Prose.Repetition").asString());
    }

    @Test
    void readsTrueAndFalseAsBooleans() {
        JsonNode parsed = new YamlText("flag: true\n").parsed();
        assertTrue(parsed.get("flag").isBoolean());
    }

    @Test
    void refusesMoreThanOneDocument() {
        assertThrows(
            FailedRunException.class, () -> new YamlText("rules: {}\n---\nrules: {}\n").parsed()
        );
    }

    @Test
    void refusesAnAlias() {
        String text = "document:\n  header: &shared |-\n    text\n  about: *shared\n";
        assertThrows(FailedRunException.class, () -> new YamlText(text).parsed());
    }

    @Test
    void refusesACustomTag() {
        assertThrows(
            FailedRunException.class, () -> new YamlText("rules: !custom {}\n").parsed()
        );
    }

    @Test
    void refusesADuplicateKey() {
        assertThrows(
            FailedRunException.class,
            () -> new YamlText("rules:\n  Prose.Repetition: on\n  Prose.Repetition: off\n").parsed()
        );
    }

    @Test
    void refusesTextThatIsNotYaml() {
        assertThrows(FailedRunException.class, () -> new YamlText("rules: [\n").parsed());
    }

    @Test
    void keepsALiteralBlockScalarVerbatim() {
        JsonNode parsed = new YamlText("document:\n  about: |-\n    == About\n\n    Body.\n").parsed();
        assertEquals("== About\n\nBody.", parsed.get("document").get("about").asString());
    }
}
