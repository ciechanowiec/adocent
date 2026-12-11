package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.vocabulary.VocabularyAssembly;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Polish embedded filesystem terms and their English project counterparts preserve spelling boundaries.
 */
class FilesystemSpellingTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/filesystem-spelling/passing.csv", numLinesToSkip = 1)
    void acceptsFilesystemTermsAcrossInlineMarkup(Language language, String prose) {
        assertEquals(List.of(), this.findings(language, prose), prose);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/filesystem-spelling/failing.csv", numLinesToSkip = 1)
    void retainsMalformedTermsAndNearbyErrorsAtTheirSourceColumns(
        Language language, String prose, String rejected
    ) {
        List<LanguageToolFinding> findings = this.findings(language, prose);
        assertEquals(1, findings.size(), prose + ": " + findings);
        LanguageToolFinding finding = findings.getFirst();
        int start = prose.indexOf(rejected);
        assertEquals(start + 1, finding.finding().span().startColumn());
        assertEquals(start + rejected.length(), finding.finding().span().endColumn());
    }

    @SneakyThrows
    private List<LanguageToolFinding> findings(Language language, String prose) {
        Path input = this.root.resolve("notes.adoc");
        Files.writeString(input, "= Test%n%n%s%n".formatted(prose));
        Path terms = this.root.resolve("vocabulary.txt");
        Files.writeString(terms, language == Language.ENGLISH ? "[Ii]node\n[Ii]nodes\n" : "");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), language).parsed();
        Vocabulary vocabulary = new VocabularyAssembly(language, terms).assembled();
        return new LanguageToolCheck(document, vocabulary).raised().stream()
            .filter(finding -> finding.rule().name().startsWith("MORFOLOGIK_RULE_"))
            .toList();
    }
}
