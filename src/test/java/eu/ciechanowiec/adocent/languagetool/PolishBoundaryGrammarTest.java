package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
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
 * Synthetic counts, clauses and alternatives preserve their grammatical boundaries in both languages.
 *
 * <p>English does not require Polish case endings or the same clause commas. Paired English
 * failures retain number agreement, relative-verb agreement, comma spacing and repeated-word checks
 * within the corresponding constructions instead of imposing Polish punctuation on English prose.
 */
class PolishBoundaryGrammarTest {

    private static final Set<String> POLISH = Set.of(
        "NIEZGODNOSC_PRZYPADKU_PO_LICZEBNIKU", "BRAK_PRZECINKA_GDY", "ROWNIE_JAK",
        "ZDANIE_PODRZEDNE_Z_KTORY_LUB_JAKI", "BRAK_PRZECINKA_ANI"
    );

    private static final Set<String> ENGLISH = Set.of(
        "CD_NN", "COMMA_PARENTHESIS_WHITESPACE", "PLURAL_THAT_WHICH_WHO_AGREEMENT", "ENGLISH_WORD_REPEAT_RULE"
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
            "Dwadzieścia jeden z dwustu."
        }
    )
    void retainsNumeralFindingsWithoutACompatibleCompleteCount(String body) {
        assertEquals(1, this.findings(Language.POLISH, body).size(), body);
    }

    @SneakyThrows
    private List<LanguageToolFinding> findings(Language language, String body) {
        Path input = this.root.resolve("boundaries." + language.label() + ".adoc");
        Files.writeString(input, "= Boundaries\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        Set<String> rules = language == Language.POLISH ? POLISH : ENGLISH;
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rules.contains(finding.rule().name())).toList();
    }
}
