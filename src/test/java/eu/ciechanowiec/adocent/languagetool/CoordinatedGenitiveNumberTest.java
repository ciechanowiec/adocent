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
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/coordinated-genitive/failing.csv", numLinesToSkip = 1)
    void retainsIndependentAgreementFindingsAtTheirOriginalColumns(Language language, String body, String rejected) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        int start = body.indexOf(rejected);
        assertEquals(start + 1, finding.finding().span().startColumn());
        assertEquals(start + rejected.length(), finding.finding().span().endColumn());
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
        assertEquals(1, this.findings(Language.POLISH, body).size(), body);
    }

    @SneakyThrows
    private List<LanguageToolFinding> findings(Language language, String body) {
        Path input = this.root.resolve("counts." + language.label() + ".adoc");
        Files.writeString(input, "= Counts\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        String rule = language == Language.POLISH ? POLISH : ENGLISH;
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rule.equals(finding.rule().name()))
            .toList();
    }
}
