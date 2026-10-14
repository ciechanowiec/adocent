package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Synthetic nominal phrases preserve their grammatical roles and genuine agreement findings.
 */
class PolishAgreementTest {

    private static final Set<String> POLISH = Set.of(
        "SUBST_ADJ_UNIFY", "ADJ_SUBST_ADJ_UNIFY", "TA_KSIAZKA",
        "NIEZGODNO_PRZYPADKW_PRZYMIOTNIKA_I_RZECZOWNIKA_RODZAJU_ESKIEGO"
    );

    private static final Set<String> ENGLISH = Set.of(
        "AGREEMENT_SENT_START", "SINGULAR_AGREEMENT_SENT_START", "THIS_NNS"
    );

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/polish-agreement/passing.csv", numLinesToSkip = 1)
    void acceptsIndependentNominalRolesAndCompatibleForms(Language language, String body) {
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/polish-agreement/failing.csv", numLinesToSkip = 1)
    void retainsAgreementErrorsAtTheirOriginalColumns(
        Language language, String body, String rule, String rejected
    ) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        assertEquals(rule, finding.rule().name());
        int start = Pattern.compile("(?<!\\p{L})" + Pattern.quote(rejected)).matcher(body).results()
            .findFirst().orElseThrow().start();
        assertEquals(start + 1, finding.finding().span().startColumn());
        assertEquals(start + rejected.length(), finding.finding().span().endColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "== Zakończenie rejestrowania oczekujących",
            "|===\n|Nazwa |Zakończenie rejestrowania oczekujących\n|===",
            ". Zakończenie rejestrowania oczekujących."
        }
    )
    void acceptsNominalParticiplesInPolishHeadingsTablesAndLists(String body) {
        assertEquals(List.of(), this.findings(Language.POLISH, body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "== Completion of visitor registration",
            "|===\n|Name |Completion of visitor registration\n|===",
            ". Completion of visitor registration."
        }
    )
    void acceptsCorrespondingEnglishHeadingsTablesAndLists(String body) {
        assertEquals(List.of(), this.findings(Language.ENGLISH, body), body);
    }

    private List<LanguageToolFinding> findings(Language language, String body) {
        return new RuleSetCheck(this.root, "Agreement", POLISH, ENGLISH).findings(language, body);
    }
}
