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
 * Which repeated sentences the rule reports: a sentence of an earlier paragraph said again, named
 * by its line, or by its line and file when it stands in an included file, a repeat inside one
 * paragraph, and which it leaves alone: a short repeat, and two different sentences.
 */
class RestatementTest {

    private static final String NAME = "document.adoc";

    private static final String INCLUDED = "included.adoc";

    private static final String SENTENCE = "The cache is cleared whenever a record of the table changes.";

    private static final String REWORDED = "Whenever a record of the table changes, the cache is cleared.";

    private static final String SHORT = "The cache is cleared.";

    private static final String OTHER = "Every report lists the name of the reviewer who signed it.";

    private static final String AT_LINE_THREE = "Sentence restates the sentence at line 3";

    @Test
    void reportsALaterParagraphSayingAnEarlierSentenceAgain(@TempDir Path root) {
        assertEquals(List.of(AT_LINE_THREE), messages(root, "%s%n%n%s".formatted(SENTENCE, REWORDED)));
    }

    @Test
    void reportsEveryLaterRepeatAgainstTheFirstSentence(@TempDir Path root) {
        assertEquals(
            List.of(AT_LINE_THREE, AT_LINE_THREE),
            messages(root, "%s%n%n%s%n%n%s".formatted(SENTENCE, SENTENCE, SENTENCE))
        );
    }

    @Test
    void leavesAShortRepeatAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "%s%n%n%s".formatted(SHORT, SHORT)));
    }

    @Test
    void reportsARepeatInsideOneParagraph(@TempDir Path root) {
        assertEquals(List.of(AT_LINE_THREE), messages(root, "%s %s".formatted(SENTENCE, SENTENCE)));
    }

    @Test
    void leavesTwoDifferentSentencesAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "%s%n%n%s".formatted(SENTENCE, OTHER)));
    }

    @Test
    @SneakyThrows
    void namesTheFileOfAnEarlierSentenceInAnotherFile(@TempDir Path root) {
        Files.writeString(root.resolve(INCLUDED), "%s%n".formatted(SENTENCE));
        assertEquals(
            List.of("Sentence restates the sentence at line 1 of %s".formatted(INCLUDED)),
            messages(root, "include::%s[]%n%n%s".formatted(INCLUDED, SENTENCE))
        );
    }

    @SneakyThrows
    private static List<String> messages(Path root, String prose) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        Document document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
        return new Restatement().findings(document).stream().map(Finding::message).toList();
    }
}
