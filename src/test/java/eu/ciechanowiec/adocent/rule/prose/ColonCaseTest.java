package eu.ciechanowiec.adocent.rule.prose;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Which capitalized words after a colon the rule leaves alone.
 *
 * <p>The rule reads the shape of the word rather than a list of the names it knows, so what it lets
 * through is a property of three expressions and not of any document. The fixture of the rule shows
 * one common word being objected to. The three shapes a defined term is written in are shown here,
 * because a fixture can only ever carry one of them at a time.
 *
 * <p>The fourth thing it lets through is not a shape at all but the vocabulary of the document, so
 * the two answers that vocabulary gives are read here as well: a term written in one case is a name
 * and stands, and a term offering both cases states nothing and is objected to like any word.
 */
class ColonCaseTest {

    private static final String NAME = "document.adoc";

    @Test
    void leavesAWordWrittenInCapitalsAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "The header names one field: HTTP carries it."));
    }

    @Test
    void leavesAWordWithACapitalInsideItAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "The pool names one type: HikariPool answers it."));
    }

    @Test
    void leavesAQualifiedNameAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "The run reads one file: Pool.properties holds it."));
    }

    @Test
    void objectsToACommonWordWrittenAfterAColon(@TempDir Path root) {
        assertEquals(
            List.of("'Value' is a common word capitalized directly after a colon"),
            messages(root, "The rule reads one field: Value stands after the colon.")
        );
    }

    @Test
    void leavesAWordTheVocabularyFixesTheCaseOfAlone(@TempDir Path root) {
        assertEquals(
            List.of(),
            messages(
                root,
                "The image carries one converter: Pandoc answers for it.",
                new Vocabulary(Set.of("Pandoc"))
            )
        );
    }

    @Test
    void objectsToAWordTheVocabularyAcceptsInEitherCase(@TempDir Path root) {
        assertEquals(
            List.of("'Servlet' is a common word capitalized directly after a colon"),
            messages(
                root,
                "The container names one component: Servlet answers for it.",
                new Vocabulary(Set.of("Servlet", "servlet"))
            )
        );
    }

    private static List<String> messages(Path root, String prose) {
        return messages(root, prose, new Vocabulary(Set.of()));
    }

    @SneakyThrows
    private static List<String> messages(Path root, String prose, Vocabulary vocabulary) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.required(file), Language.ENGLISH
        ).parsed();
        return new ColonCase(vocabulary).findings(document).stream()
            .map(Finding::message)
            .toList();
    }
}
