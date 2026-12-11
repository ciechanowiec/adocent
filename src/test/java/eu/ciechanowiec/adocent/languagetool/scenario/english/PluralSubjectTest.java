package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A plural noun before {@code form} read as the verb a misspelled {@code from} would follow. A token
 * the dictionary reads only as a plural noun is the subject of {@code form}, and a token with any verb
 * reading, such as {@code downloads}, keeps the finding.
 */
class PluralSubjectTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "TYPO_FORM_FROM");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Each child is adapted to the model, and the resulting instances form the list.",
            "The cache holds entries. Each child is adapted to the model, and the resulting instances form the list."
        }
    )
    void omitsTheVerbAgreeingWithAPluralSubject(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Hope to hear form them later today.",
            "The data comes form the server.",
            "The user downloads form the server."
        }
    )
    void reportsFormAfterAVerb(String sentence, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(sentence));
    }
}
