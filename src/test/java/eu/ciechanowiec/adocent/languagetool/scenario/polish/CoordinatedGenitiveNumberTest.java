package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Synthetic coordinated counts preserve shared prepositions and independent agreement findings.
 */
class CoordinatedGenitiveNumberTest {

    private static final String POLISH = "SKLADNIA_LICZEBNIKA";

    private static final String ENGLISH = "CD_NN";

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/coordinated-genitive/passing.csv", numLinesToSkip = 1)
    void acceptsCorrectNounsInCoordinatedCounts(Language language, String body) {
        assertEquals(List.of(), this.check().findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/coordinated-genitive/failing.csv", numLinesToSkip = 1)
    void retainsIndependentAgreementFindingsAtTheirOriginalColumns(Language language, String body, String rejected) {
        this.check().assertSingleAt(language, body, rejected);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zestaw składa się z 17 panelami i 2 modułów.",
            "Zestaw składa się z 17 zorbli i 2 modułów.",
            "Zestaw składa się z 17 paneli że 2 modułów.",
            "Zestaw składa się z 17 paneli; i 2 modułów."
        }
    )
    void retainsPolishFindingWithoutAnUnbrokenGenitiveCoordination(String body) {
        assertEquals(1, this.check().findings(Language.POLISH, body).size(), body);
    }

    private SingleRuleCheck check() {
        return new SingleRuleCheck(this.root, "Counts", POLISH, ENGLISH);
    }
}
