package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Technical noun readings enter ordinary grammar checks without exempting nearby errors.
 *
 * <p>English counterparts exercise number agreement because English nouns and adjectives don't
 * express the Polish case and gender contrasts. Plant examples preserve the older homonym readings.
 */
class TechnicalNounGrammarTest {

    private static final Set<String> POLISH = Set.of(
        "PREP_CASUS", "SUBST_ADJ_UNIFY", "ADJ_SUBST_ADJ_UNIFY"
    );

    private static final Set<String> ENGLISH = Set.of(
        "AGREEMENT_SENT_START", "SINGULAR_AGREEMENT_SENT_START", "THIS_NNS", "PLURAL_VERB_AFTER_THIS",
        "MASS_AGREEMENT", "DT_NNS_AGREEMENT"
    );

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/technical-nouns/passing.csv", numLinesToSkip = 1)
    void acceptsTechnicalAndPlantNounsWithCompatibleForms(Language language, String body) {
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/technical-nouns/failing.csv", numLinesToSkip = 1)
    void retainsCaseAndAgreementFindingsAtTheirSourceColumns(
        Language language, String body, String rule, String rejected
    ) {
        this.check().assertSingleAt(language, body, rule, rejected);
    }

    private List<LanguageToolFinding> findings(Language language, String body) {
        return this.check().findings(language, body);
    }

    private RuleSetCheck check() {
        return new RuleSetCheck(this.root, "Network", POLISH, ENGLISH);
    }
}
