package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * A number written in digits and repeated in words states one value in both forms.
 */
class AmountInWordsTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/convention/amount-in-words/failing.csv", numLinesToSkip = 1)
    void reportsDigitsAndWordsThatStateDifferentNumbers(Language language, String sentence, String number) {
        List<Finding> findings = this.findings(language, sentence);
        assertEquals(1, findings.size(), sentence);
        Finding finding = findings.getFirst();
        assertEquals(sentence.indexOf(number) + 1, finding.span().startColumn(), sentence);
        assertEquals(sentence.indexOf(')', sentence.indexOf(number)) + 1, finding.span().endColumn(), sentence);
        String words = language == Language.POLISH ? "' i zapis słowny '" : "' and its words '";
        assertTrue(finding.message().startsWith("'" + number + words), finding.message());
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/convention/amount-in-words/passing.csv", numLinesToSkip = 1)
    void acceptsAgreeingFormsAndWordsItCannotRead(Language language, String sentence) {
        assertEquals(List.of(), this.findings(language, sentence), sentence);
    }

    @Test
    void readsTheMarkerLanguageRatherThanTheDocumentLanguage() {
        assertEquals(
            1, this.findings(Language.ENGLISH, "Kara wynosi 7700 zł (słownie: siedem tysięcy złotych).").size()
        );
        assertEquals(1, this.findings(Language.POLISH, "The fee is $300 (in words: four hundred dollars).").size());
    }

    @SneakyThrows
    private List<Finding> findings(Language language, String body) {
        Path file = this.root.resolve("amounts.adoc");
        Files.writeString(file, "= Amounts\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), language).parsed();
        return new AmountInWords().findings(document);
    }
}
