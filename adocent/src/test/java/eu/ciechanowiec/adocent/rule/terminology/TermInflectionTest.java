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
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Invented names do not turn dictionary-backed inflections into spelling inconsistencies.
 */
class TermInflectionTest {

    private static final TermForm RULE = new TermForm(new Vocabulary(Set.of()));

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/terminology/inflection/passing.csv", numLinesToSkip = 1)
    void acceptsGrammaticalFormsBesideUnfamiliarNames(Language language, String body) {
        assertEquals(List.of(), RULE.findings(this.parsed(language, body)), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/terminology/inflection/failing.csv", numLinesToSkip = 1)
    void retainsTheFindingAndSourceColumnForAnActualTermInconsistency(
        Language language, String body, String rejected
    ) {
        List<Finding> findings = RULE.findings(this.parsed(language, body));
        assertEquals(1, findings.size(), findings.toString());
        Finding finding = findings.getFirst();
        int start = body.indexOf(rejected);
        assertEquals(start + 1, finding.span().startColumn());
        assertEquals(start + rejected.length(), finding.span().endColumn());
    }

    @SneakyThrows
    private ParsedDocument parsed(Language language, String body) {
        Path input = this.root.resolve("terms." + language.label() + ".adoc");
        Files.writeString(input, "= Terms\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), language).parsed();
    }
}
