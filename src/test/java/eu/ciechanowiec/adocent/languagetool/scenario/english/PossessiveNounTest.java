package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Determined noun possessives whose noun reading the sentence disambiguator discarded.
 */
class PossessiveNounTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "VERB_APOSTROPHE_S");

    private static final char TYPOGRAPHIC_APOSTROPHE = 0x2019;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The server reads either request's cookie.",
            "It reads either request's cookie.",
            "The server reads either report's title.",
            "The server reads either request's secure cookie.",
            "The server reads either request's alleged cookie.",
            "The server reads either request's completed cookie.",
            "The server reads either request's cookies.",
            "The server reads _either request's cookie_."
        }
    )
    void omitsADeterminedDictionaryNounPossessive(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @Test
    void omitsAPossessiveWithATypographicApostrophe(@TempDir Path root) {
        String prose = "The server reads either request%ss cookie.".formatted(TYPOGRAPHIC_APOSTROPHE);
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "It request's a cookie.",
            "We request's cookies.",
            "It either request's cookies or rejects them.",
            "The servers either request's cookies or reject them.",
            "The users either report's errors or ignore them.",
            "The reports either request's cookies or reject them.",
            "The requests either request's cookies or reject them.",
            "She seem's happy.",
            "If this become's a problem, stop the test.",
            "The server reads either become's cookie.",
            "The server reads either request's.",
            "The server reads either request's secure.",
            "The server reads either request's, cookie.",
            "The air get's colder."
        }
    )
    void retainsVerbErrorsAndUnestablishedPossessives(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
