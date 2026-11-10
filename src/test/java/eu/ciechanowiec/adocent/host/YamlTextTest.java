package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

class YamlTextTest {

    private static final String POLISH = "document:\n  header: Zażółć gęślą jaźń\n";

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

    /*
     * A configuration saved by a Windows editor in its Central European code page used to stop the
     * run with a bare "Reading ... failed" that named the path inside the container and dropped why.
     */
    @Test
    @SneakyThrows
    void namesAConfigurationFileThatIsNotUtf8TextAndAsksForUtf8(@TempDir Path root) {
        Path file = Files.writeString(root.resolve("adocent.yaml"), POLISH, Charset.forName("windows-1250"));
        FailedRunException failure = assertThrows(FailedRunException.class, () -> YamlText.at(file));
        String message = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(message.startsWith("The configuration file "), message);
        assertTrue(message.endsWith(" is not UTF-8 text. Save it with UTF-8 encoding"), message);
    }

    @Test
    @SneakyThrows
    void readsAConfigurationFileSavedAsUtf8(@TempDir Path root) {
        Path file = Files.writeString(root.resolve("adocent.yaml"), POLISH);
        assertEquals("Zażółć gęślą jaźń", YamlText.at(file).parsed().get("document").get("header").asString());
    }

    @Test
    void keepsALiteralBlockScalarVerbatim() {
        JsonNode parsed = new YamlText("document:\n  about: |-\n    == About\n\n    Body.\n").parsed();
        assertEquals("== About\n\nBody.", parsed.get("document").get("about").asString());
    }
}
