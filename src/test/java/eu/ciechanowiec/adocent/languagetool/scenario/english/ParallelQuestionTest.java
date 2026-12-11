package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.languagetool.RuleSetCheck;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Two question phrases with an infinitive each stand in a series, and a verb introducing a question stays read.
 *
 * <p>English takes no comma before a question a verb introduces, while Polish requires one. Both
 * languages separate two question phrases of a series, such as {@code what to know, what to bring},
 * with a comma, and neither reports it, also inside link text with a coded comma. A verb introducing
 * a question stays reported in each language: English for the comma it has, Polish for the comma it
 * lacks. So does a question after the comma without its own infinitive, and a question phrase whose
 * verb has its own subject.
 */
class ParallelQuestionTest {

    private static final Set<String> POLISH = Set.of("WIEDZIEC_CO");

    private static final Set<String> ENGLISH = Set.of("NO_COMMA_BEFORE_INDIRECT_QUESTION");

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/parallel-questions/passing.csv", numLinesToSkip = 1)
    void acceptsTwoQuestionPhrasesInASeries(Language language, String body) {
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/parallel-questions/failing.csv", numLinesToSkip = 1)
    void retainsAQuestionIntroducedByAVerb(Language language, String body, String rule, int column) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        assertEquals(rule, finding.rule().name());
        assertEquals(column, finding.finding().span().startColumn());
    }

    private List<LanguageToolFinding> findings(Language language, String body) {
        return new RuleSetCheck(this.root, "Questions", POLISH, ENGLISH).findings(language, body);
    }
}
