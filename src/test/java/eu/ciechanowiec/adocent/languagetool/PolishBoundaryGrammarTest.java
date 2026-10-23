package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Synthetic counts, clauses and alternatives preserve their grammatical boundaries in both languages.
 *
 * <p>English does not require Polish case endings or the same clause commas. Paired English
 * failures retain number agreement, relative-verb agreement, comma spacing and repeated-word checks
 * within the corresponding constructions instead of imposing Polish punctuation on English prose.
 *
 * <p>A repeated {@code lub} or {@code oraz} opening members of different kinds joins two separate
 * pairs and takes no comma, while a series of three members keeps its finding. An English counterpart
 * of a doubled conjunction stays reported as a repeated word. A number with one letter closed by a
 * period or following a legal unit designates an inserted article in Polish and an article or paragraph
 * in English. Neither is reported, while a wrong ordinal ending stays reported in both languages, also
 * after a unit that designates another number.
 */
class PolishBoundaryGrammarTest {

    private static final Set<String> POLISH = Set.of(
        "NIEZGODNOSC_PRZYPADKU_PO_LICZEBNIKU", "BRAK_PRZECINKA_GDY", "ROWNIE_JAK",
        "ZDANIE_PODRZEDNE_Z_KTORY_LUB_JAKI", "BRAK_PRZECINKA_ANI", "LICZEBNIKI"
    );

    private static final Set<String> ENGLISH = Set.of(
        "CD_NN", "COMMA_PARENTHESIS_WHITESPACE", "PLURAL_THAT_WHICH_WHO_AGREEMENT", "ENGLISH_WORD_REPEAT_RULE",
        "ORDINAL_NUMBER_SUFFIX"
    );

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/polish-boundaries/passing.csv", numLinesToSkip = 1)
    void acceptsIndependentConstructionsAndNativeInflections(Language language, String body) {
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/polish-boundaries/failing.csv", numLinesToSkip = 1)
    void retainsGenuineFindingsAtTheirWrittenColumns(Language language, String body, String rule, int column) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        assertEquals(rule, finding.rule().name());
        assertEquals(column, finding.finding().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Dwadzieścia jeden z dwustu studentów odrzucono.",
            "Dwadzieścia jeden z dwustu zorbli odrzucono.",
            "Dwadzieścia jeden z dwustu.",
            "Trzydzieści jeden z dwustu nowe wnioski odrzucono."
        }
    )
    void retainsNumeralFindingsWithoutACompatibleCompleteCount(String body) {
        assertEquals(1, this.findings(Language.POLISH, body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "W hotelu albo dworcu można czytać albo pisać.",
            "Hotel albo na dworcu można czytać albo pisać.",
            "W hotelu albo na dworcu można czytanie albo pisać.",
            "W hotelu albo na dworcu można czytać albo pisanie."
        }
    )
    void retainsAlternativeFindingsWithoutTwoPrepositionalObjectsAndTwoActions(String body) {
        assertEquals(1, this.findings(Language.POLISH, body).size(), body);
    }

    private List<LanguageToolFinding> findings(Language language, String body) {
        return new RuleSetCheck(this.root, "Boundaries", POLISH, ENGLISH).findings(language, body);
    }
}
