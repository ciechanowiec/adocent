package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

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
            ? "Zespół wybrał ofertę wiążącą." : "Staff chose the choice record.";
        String changed = language == Language.POLISH
            ? "Zespół wybrał Ofertę Wiążącą." : "Staff chose the Choice Record.";
        Files.writeString(this.root.resolve("first.adoc"), chosen + "\n");
        Files.writeString(this.root.resolve("second.adoc"), changed + "\n");
        List<Finding> findings = this.findings(language, "include::first.adoc[]\n\ninclude::second.adoc[]");
        assertEquals(1, findings.size(), findings.toString());
        Finding finding = findings.getFirst();
        assertEquals(Path.of("second.adoc"), finding.span().path());
        assertEquals(1, finding.span().startLine());
        String rejected = language == Language.POLISH ? "Ofertę Wiążącą" : "Choice Record";
        assertEquals(changed.indexOf(rejected) + 1, finding.span().startColumn());
    }

    @ParameterizedTest
    @MethodSource("sharedLines")
    void keepsATermAndAWordReportedApartOnOneLine(Language language, String body, List<String> rejected) {
        List<Finding> findings = this.findings(language, body);
        String last = body.substring(body.lastIndexOf('\n') + 1);
        long line = FIRST_BODY_LINE + body.chars().filter(character -> character == '\n').count();
        assertEquals(
            rejected.stream().map(written -> last.indexOf(written) + 1).sorted().toList(),
            findings.stream().map(finding -> finding.span().startColumn()).sorted().toList(), findings.toString()
        );
        assertEquals(
            List.of(line), findings.stream().map(finding -> (long) finding.span().startLine()).distinct().toList()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void keepsATermAndAWordReportedInDifferentFilesOnOneLineNumber(Language language) {
        boolean polish = language == Language.POLISH;
        String chosen = polish ? "Zespół wybrał ofertę wiążącą. Sieć Wi-Fi działa w biurze. Router Wi-Fi stoi w holu."
            : "Staff chose the choice record. The filesystem holds data. The filesystem is mounted.";
        String term = polish ? "Zespół wybrał Ofertę Wiążącą." : "Staff chose the Choice Record.";
        String word = polish ? "Nowy router WiFi stoi w holu." : "Staff now use the file system.";
        Files.writeString(this.root.resolve("first.adoc"), chosen + "\n");
        Files.writeString(this.root.resolve("second.adoc"), term + "\n");
        Files.writeString(this.root.resolve("third.adoc"), word + "\n");
        List<Finding> findings = this.findings(
            language, "include::first.adoc[]\n\ninclude::second.adoc[]\n\ninclude::third.adoc[]"
        );
        assertEquals(
            List.of(Path.of("second.adoc"), Path.of("third.adoc")),
            findings.stream().map(finding -> finding.span().path()).sorted().toList(), findings.toString()
        );
        assertEquals(List.of(1), findings.stream().map(finding -> finding.span().startLine()).distinct().toList());
    }

    static Stream<Arguments> sharedLines() {
        String english = "Staff chose the choice record. The filesystem holds data. The filesystem is mounted.\n\n";
        String polish = "Zespół wybrał ofertę wiążącą. Sieć Wi-Fi działa w biurze. Router Wi-Fi stoi w holu.\n\n";
        return Stream.of(
            Arguments.of(
                Language.ENGLISH, english + "Staff chose the Choice Record on the file system.",
                List.of("Choice Record", "file system")
            ),
            Arguments.of(
                Language.ENGLISH, english + "The file system keeps the Choice Record.",
                List.of("file system", "Choice Record")
            ),
            Arguments.of(
                Language.POLISH, polish + "Zespół wybrał Ofertę Wiążącą przez WiFi.",
                List.of("Ofertę Wiążącą", "WiFi")
            ),
            Arguments.of(
                Language.POLISH, polish + "Sieć WiFi przesłała Ofertę Wiążącą.",
                List.of("WiFi", "Ofertę Wiążącą")
            )
        );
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
