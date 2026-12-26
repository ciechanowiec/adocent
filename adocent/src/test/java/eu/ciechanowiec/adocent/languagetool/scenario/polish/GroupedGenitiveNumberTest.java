package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Synthetic grouped counts preserve preposition scope and independent agreement findings.
 */
class GroupedGenitiveNumberTest {

    private static final String POLISH = "SKLADNIA_LICZEBNIKA";

    private static final String ENGLISH = "CD_NN";

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/grouped-genitive/passing.csv", numLinesToSkip = 1)
    void acceptsCorrectNounsAfterGroupedCounts(Language language, String body) {
        assertEquals(List.of(), this.check().findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/grouped-genitive/failing.csv", numLinesToSkip = 1)
    void retainsOtherAgreementFindingsAtTheirOriginalColumns(Language language, String body, String rejected) {
        this.check().assertSingleAt(language, body, rejected);
    }

    private SingleRuleCheck check() {
        return new SingleRuleCheck(this.root, "Counts", POLISH, ENGLISH);
    }
}
