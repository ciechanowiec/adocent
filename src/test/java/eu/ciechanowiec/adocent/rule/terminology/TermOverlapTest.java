package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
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
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Overlapping term fragments are distinct from independently authored terminology choices.
 */
class TermOverlapTest {

    private static final TermForm RULE = new TermForm(new Vocabulary(Set.of()));

    private static final int FIRST_BODY_LINE = 3;

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/terminology/overlap/passing.csv", numLinesToSkip = 1)
    void acceptsOverlappingFragmentsWithoutChangingConsistentNames(Language language, String body) {
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/terminology/overlap/failing.csv", numLinesToSkip = 1)
    void reportsIndependentInconsistenciesAtTheirOriginalPositions(
        Language language, String body, String rejected
    ) {
        List<Finding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        Finding finding = findings.getFirst();
        int start = body.indexOf(rejected);
        long line = FIRST_BODY_LINE + body.substring(0, start).chars().filter(character -> character == '\n').count();
        int column = start - body.lastIndexOf('\n', start);
        assertEquals(line, finding.span().startLine());
        assertEquals(column, finding.span().startColumn());
        assertEquals(column + rejected.length() - 1, finding.span().endColumn());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void keepsOccurrencesInDifferentIncludedFilesIndependent(Language language) {
        String chosen = language == Language.POLISH
            ? "Zespół wybrał Ofertę Wiążącą." : "Staff chose the choice record.";
        String changed = language == Language.POLISH
            ? "Zespół wybrał Wiążącą Ofertę." : "Staff chose the Choice Record.";
        Files.writeString(this.root.resolve("first.adoc"), chosen + "\n");
        Files.writeString(this.root.resolve("second.adoc"), changed + "\n");
        List<Finding> findings = this.findings(language, "include::first.adoc[]\n\ninclude::second.adoc[]");
        assertEquals(1, findings.size(), findings.toString());
        Finding finding = findings.getFirst();
        assertEquals(Path.of("second.adoc"), finding.span().path());
        assertEquals(1, finding.span().startLine());
        String rejected = language == Language.POLISH ? "Wiążącą Ofertę" : "Choice Record";
        assertEquals(changed.indexOf(rejected) + 1, finding.span().startColumn());
    }

    @SneakyThrows
    private List<Finding> findings(Language language, String body) {
        Path input = this.root.resolve("terms." + language.label() + ".adoc");
        Files.writeString(input, "= Terms\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        return RULE.findings(parsed);
    }
}
