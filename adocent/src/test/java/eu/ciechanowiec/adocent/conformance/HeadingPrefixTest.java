package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.english.EnglishChecks;
import eu.ciechanowiec.adocent.rule.polish.PolishChecks;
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
 * Synthetic item labels leave each language's title capitalization and source locations intact.
 */
class HeadingPrefixTest {

    private static final Vocabulary VOCABULARY = new Vocabulary(Set.of("lower Case Name"));

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/heading-prefix/passing.csv", numLinesToSkip = 1)
    void acceptsTitlesAndRetainsTheActualOpeningWord(Language language, String heading) {
        assertEquals(List.of(), this.findings(language, heading), heading);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/heading-prefix/failing.csv", numLinesToSkip = 1)
    void rejectsCaseDefectsAtTheOriginalHeadingLocation(Language language, String heading) {
        List<Finding> findings = this.findings(language, heading);
        assertEquals(1, findings.size(), heading);
        Finding finding = findings.getFirst();
        assertEquals("== ".length() + 1, finding.span().startColumn());
        assertEquals("== ".length() + heading.length(), finding.span().endColumn());
        assertEquals(1, finding.span().startLine());
        assertEquals(Path.of("heading.adoc"), finding.span().path());
    }

    @SneakyThrows
    private List<Finding> findings(Language language, String heading) {
        Path input = this.root.resolve("heading.adoc");
        Files.writeString(input, "== " + heading + "\n\nText.\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        List<BuiltInCheck> rules = language == Language.ENGLISH ? new EnglishChecks(VOCABULARY).all()
            : new PolishChecks(VOCABULARY).all();
        String name = language == Language.ENGLISH ? "HeadingTitleCase" : "HeadingSentenceCase";
        return rules.stream().filter(rule -> rule.id().name().equals(name)).findFirst().orElseThrow().findings(parsed);
    }
}
