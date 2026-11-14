package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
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
 * A Polish full date or month and year closes its year with the marker r., and the finding names
 * the date with it. An English date takes no marker.
 */
class DateMarkerTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/convention/date-marker/failing.csv", numLinesToSkip = 1)
    void reportsAPolishDateWithoutTheMarkerAndNamesTheForm(String sentence, String found, String kind) {
        List<Finding> findings = this.findings(Language.POLISH, sentence);
        assertEquals(1, findings.size(), sentence);
        Finding finding = findings.getFirst();
        assertEquals(sentence.indexOf(found) + 1, finding.span().startColumn(), sentence);
        String expected = "worded".equals(kind) ? "Napisz '%1$s r.' zamiast '%1$s roku'".formatted(found)
            : "Napisz '%s r.': polska data kończy rok skrótem 'r.'".formatted(found);
        assertEquals(expected, finding.message());
        assertTrue(finding.message().contains("'" + found + " r.'"), finding.message());
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/convention/date-marker/passing.csv", numLinesToSkip = 1)
    void acceptsTheMarkerABareYearAndQuotedWording(String sentence) {
        assertEquals(List.of(), this.findings(Language.POLISH, sentence), sentence);
    }

    @Test
    void readsAnEnglishDateWithoutAMarker() {
        assertEquals(List.of(), this.findings(Language.ENGLISH, "The team sampled on 3 March 2028 and in May 2028."));
    }

    @Test
    void readsAPolishSpanInAnEnglishDocumentWithTheMarker() {
        List<Finding> found = this.findings(
            Language.ENGLISH, "The Polish term is [.lang-pl]_3 marca 2028_, while [.lang-pl]_4 marca 2028 r._ passes."
        );
        assertEquals(1, found.size());
        assertEquals("Write '3 marca 2028 r.': a Polish date closes its year with 'r.'", found.getFirst().message());
    }

    @Test
    void namesTheMarkedFormsForANumericDate() {
        List<Finding> found = this.findings(
            Language.POLISH, "Termin to 2028-03-03."
        );
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("'31 sierpnia 2028 r.', 'sierpień 2028 r.'"));
    }

    @SneakyThrows
    private List<Finding> findings(Language language, String body) {
        Path file = this.root.resolve("dates.adoc");
        Files.writeString(file, "= Dates\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), language).parsed();
        return new DateFormat().findings(document);
    }
}
