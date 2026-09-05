package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Which paragraph openings the rule reports: a demonstrative standing in for a concept the
 * paragraph before it named, on a paragraph and on a list item alike, and which it leaves alone: a
 * demonstrative naming a part of the document, a demonstrative the sentence gives no noun, a named
 * concept, and a demonstrative written past the opening of its paragraph.
 */
class ParagraphDemonstrativeTest {

    private static final String NAME = "document.adoc";

    private static final String EVICTS = "The pool evicts an entry when the record changes.";

    private static final String SHORTHAND = "This mechanism also covers the session cache.";

    private static final String REPORTED
        = "Paragraph opens with 'This', a demonstrative standing in for a concept an "
            + "earlier paragraph named; open with the name instead";

    @Test
    void reportsAParagraphOpeningWithADemonstrativeShorthand(@TempDir Path root) {
        assertEquals(List.of(REPORTED), messages(root, "%s%n%n%s".formatted(EVICTS, SHORTHAND)));
    }

    @Test
    void reportsAListItemOpeningWithADemonstrativeShorthand(@TempDir Path root) {
        assertEquals(
            List.of(
                "Paragraph opens with 'These', a demonstrative standing in for a "
                    + "concept an earlier paragraph named; open with the name instead"
            ),
            messages(root, "%s%n%n. %s%n. These figures understate the total.".formatted(EVICTS, EVICTS))
        );
    }

    @Test
    void leavesADemonstrativeNamingAPartOfTheDocumentAlone(@TempDir Path root) {
        assertEquals(
            List.of(),
            messages(root, "%s%n%n%s".formatted(EVICTS, "This section also covers the session cache."))
        );
    }

    @Test
    void leavesADemonstrativeTheSentenceGivesNoNounToTheBareRule(@TempDir Path root) {
        assertEquals(
            List.of(), messages(root, "%s%n%n%s".formatted(EVICTS, "This also covers the session cache."))
        );
    }

    @Test
    void leavesANamedConceptAlone(@TempDir Path root) {
        assertEquals(
            List.of(),
            messages(root, "%s%n%n%s".formatted(EVICTS, "The eviction policy also covers the session cache."))
        );
    }

    @Test
    void leavesADemonstrativePastTheOpeningOfItsParagraphAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "%s %s".formatted(EVICTS, SHORTHAND)));
    }

    @SneakyThrows
    private static List<String> messages(Path root, String prose) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        Document document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
        return new ParagraphDemonstrative().findings(document).stream().map(Finding::message).toList();
    }
}
