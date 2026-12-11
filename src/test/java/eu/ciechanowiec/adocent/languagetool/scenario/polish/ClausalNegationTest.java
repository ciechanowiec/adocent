package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Synthetic negations preserve clause scope and corrective contrasts in both languages.
 */
class ClausalNegationTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/clausal-negation/passing.csv", numLinesToSkip = 1)
    void acceptsNegationConfinedToItsOwnClause(Language language, String body) {
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/clausal-negation/failing.csv", numLinesToSkip = 1)
    void retainsNegationFindingsAtTheirOriginalColumns(Language language, String body, String rejected) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        int start = language == Language.POLISH ? body.lastIndexOf(" a ") + 1 : body.lastIndexOf(rejected);
        assertEquals(start + 1, finding.finding().span().startColumn());
        assertEquals(start + rejected.length(), finding.finding().span().endColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Operator nie wybrał serwera, a moduł kupił.",
            "Operator nie przyjmuje projektu, a moduł wybiera.",
            "Nie zwiększył ceny, a limit obniżył.",
            "Nie zawsze działa, a pistolety wygrywają.",
            "Filtr nie jest aktywny, a wśród modułów wybrał czujnik.",
            "Nie wybrał modułu, a drugi - ponieważ brakowało miejsca.",
            "Pierwsza opcja jest potrzebna, ponieważ moduł nie działa, a obudowę - ponieważ naprawiono.",
            "Moduł nie zapisuje danych, a serwer nadal odpowiada.",
            "Nie naprawił urządzenia, a jego obudowę wymienił."
        }
    )
    void retainsUnprovenPolishSubjectAndObjectReadings(String body) {
        assertEquals(1, this.findings(Language.POLISH, body).size(), body);
    }

    @SneakyThrows
    private List<LanguageToolFinding> findings(Language language, String body) {
        Path input = this.root.resolve("negation." + language.label() + ".adoc");
        Files.writeString(input, "= Negation\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        String rule = language == Language.POLISH ? "NIE_A" : "DOUBLE_NEGATIVE";
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rule.equals(finding.rule().name())).toList();
    }
}
