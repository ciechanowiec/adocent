package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.YamlText;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.lint.BuiltInChecks;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Clean Polish documents that the rules reading Polish words and grammar leave without a finding.
 *
 * <p>Each document is ordinary Polish prose of a kind adocent is used for: an instruction, a
 * contract and a measurement report. The rules that read Polish word lists, word forms and grammar
 * meet inflected nouns, verbs and adverbs sharing their spelling with the wording they object to,
 * and none of those readings may turn into a finding.
 */
class PolishCorpusTest {

    private static final Set<String> READING_POLISH = Set.of(
        "Prose.Exclamation", "Prose.Hyperbole", "Prose.Repetition", "Prose.ColonCase",
        "Convention.Currency", "Convention.Ranges", "Convention.OptionalPlurals",
        "Prose.TooWordy", "Prose.Needless", "Prose.Formal", "Prose.Jargon", "Prose.Cliches",
        "Prose.Archaisms", "Prose.Slang", "Prose.Cursing", "Prose.OffensiveTerms", "Prose.Nonwords",
        "Prose.Uncomparables", "Prose.Apologizing", "Terminology.Abbreviations", "Terminology.WordList",
        "Prose.BuriedVerb", "Prose.Patronizing", "Prose.ParentheticalInformation", "Prose.EditingCommentary",
        "Readability.NominalizationDensity", "Terminology.TermForm"
    );

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"instrukcja.pl.adoc", "umowa.pl.adoc", "raport.pl.adoc"})
    @SneakyThrows
    void leavesACleanPolishDocumentWithoutAFinding(String name) {
        Path file = this.root.resolve(name);
        Files.writeString(file, Files.readString(Path.of("src/test/resources/polish-corpus", name)));
        Path vocabulary = this.root.resolve(".adocent/vocabulary.txt");
        Files.createDirectories(vocabulary.getParent());
        Files.createFile(vocabulary);
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), Language.POLISH).parsed();
        EffectiveConfiguration configuration = new EffectiveConfiguration(
            new YamlText("{}").parsed(), new RuleCatalog(), Language.POLISH
        );
        List<Finding> found = new BuiltInChecks(configuration, repository, new Vocabulary(Set.of())).all().stream()
            .filter(check -> READING_POLISH.contains(check.id().toString()))
            .flatMap(check -> findings(check, parsed).stream())
            .toList();
        assertEquals(List.of(), found);
    }

    private static List<Finding> findings(BuiltInCheck check, ParsedDocument parsed) {
        return check.findings(parsed);
    }
}
