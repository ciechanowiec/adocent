package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The prose of a document keeps every surviving word at the column it was written at, blanks what
 * the parse or the wording view leaves out, and is read once for every rule that asks.
 */
class ProseTextTest {

    private static final String WRITTEN = "A sentence with `a monospaced span` inside it.";

    private static final String DOCUMENT = """
        = Title

        NOTE: %s

        * an item with `code` on its line
        """.formatted(WRITTEN);

    @Test
    void keepsEverySurvivingWordAtTheColumnItWasWrittenAt(@TempDir Path root) {
        ProseLine line = new ProseReading(parsed(root)).lines().getFirst();
        String wording = line.wording();
        assertEquals(line.written().text().length(), wording.length());
        assertEquals(line.written().text().indexOf("inside"), wording.indexOf("inside"));
        assertFalse(wording.contains("monospaced"));
        assertFalse(wording.contains("NOTE"));
    }

    @Test
    void blanksTheMarkerOfAListItemAndTheMarkupInsideIt(@TempDir Path root) {
        ProseLine line = new ProseReading(parsed(root)).lines().getLast();
        assertFalse(line.wording().contains("*"));
        assertFalse(line.wording().contains("code"));
        assertEquals(line.written().text().indexOf("on its line"), line.wording().indexOf("on its line"));
    }

    @Test
    void readsTheProseOfADocumentOnceForEveryRuleThatAsks(@TempDir Path root) {
        Document document = parsed(root);
        assertSame(new ProseReading(document).lines(), new ProseReading(document).lines());
        assertSame(new ProseReading(document).units(), new ProseReading(document).units());
        assertSame(new ProseReading(document).paragraphs(), new ProseReading(document).paragraphs());
    }

    @SneakyThrows
    private static Document parsed(Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, DOCUMENT);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
    }
}
