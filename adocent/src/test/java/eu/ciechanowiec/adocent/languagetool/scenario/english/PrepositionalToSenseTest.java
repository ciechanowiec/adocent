package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Happening to something is not the infinitive marker, while the other sense of happen still is.
 */
class PrepositionalToSenseTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "TO_NON_BASE");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Decide what should happen to forms already filed.",
            "The librarian must decide what happens to books already borrowed.",
            "Decide what happened to forms already filed.",
            "Decide what happens to requests already approved.",
            "Decide what happens to _files_ already saved."
        }
    )
    void acceptsTheNounAffectedByWhatHappens(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The clerk wants to files the report.",
            "The clerk happens to files the report.",
            "The clerk happens to books already borrowed.",
            "Decide who happens to books already borrowed.",
            "The clerk needs to files already saved.",
            "The clerk tries to books already borrowed."
        }
    )
    void retainsInfinitivesIncludingTheOtherSenseOfHappen(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
