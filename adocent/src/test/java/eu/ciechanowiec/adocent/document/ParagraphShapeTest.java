package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.prose.ParagraphShape;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A paragraph stands as a sentence of its own unless it is written in a table cell or on the line of
 * a list item without the shape of a sentence: a capital letter to open and a termination mark to end.
 */
class ParagraphShapeTest {

    private static final String NAME = "document.adoc";

    @Test
    void readsAPlainParagraphAsStanding(@TempDir Path root) {
        assertTrue(shape(root, "The report arrived.").standing());
    }

    @Test
    void readsATableCellAsAFragment(@TempDir Path root) {
        assertFalse(shape(root, "|===%n|The report arrived.%n|===".formatted()).standing());
    }

    @Test
    void readsALowercaseListItemAsAFragment(@TempDir Path root) {
        assertFalse(shape(root, "* the report arrived.").standing());
    }

    @Test
    void readsAListItemWithoutATerminationMarkAsAFragment(@TempDir Path root) {
        assertFalse(shape(root, "* The report arrived").standing());
    }

    @Test
    void readsANumberedParagraphAsStanding(@TempDir Path root) {
        assertTrue(shape(root, ". The report arrived on time.").standing());
    }

    @Test
    void readsAParagraphAttachedBelowAListItemAsStanding(@TempDir Path root) {
        Document document = parsed(root, "* one report%n+%nthe second report arrived.".formatted());
        Paragraph attached = document.body().paragraphs().getLast();
        assertTrue(new ParagraphShape(attached).standing());
    }

    /*
     * The item stands on the third line of the document, so one of the attached paragraphs has the same line
     * number in its own file.
     */
    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @SneakyThrows
    void readsAnIncludedParagraphAttachedToAListItemAsStanding(int line, @TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "\n".repeat(line - 1) + "the second report arrived.\n");
        Document document = parsed(root, "* one report%n+%ninclude::part.adoc[]".formatted());
        assertEquals(3, document.body().listItems().getFirst().span().startLine());
        assertTrue(new ParagraphShape(document.body().paragraphs().getLast()).standing());
    }

    @ParameterizedTest
    @CsvSource({"ENGLISH, participants receive materials", "POLISH, uczestnicy otrzymują materiały"})
    @SneakyThrows
    void readsAnUnmarkedClauseItemAsContinuingItsIntroduction(Language language, String prose, @TempDir Path root) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title\n\n. " + prose + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        Paragraph paragraph = new DocumentParse(repository, repository.required(file), language).model().body()
            .paragraphs().getFirst();
        assertFalse(new ParagraphShape(paragraph).standing());
    }

    @Test
    void retainsARealFragmentWithTheLanguageAwareReading(@TempDir Path root) {
        Paragraph paragraph = parsed(root, ". training materials,").body().paragraphs().getFirst();
        assertFalse(new ParagraphShape(paragraph).standing());
    }

    private static ParagraphShape shape(Path root, String prose) {
        return new ParagraphShape(parsed(root, prose).body().paragraphs().getFirst());
    }

    @SneakyThrows
    private static Document parsed(Path root, String prose) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
    }
}
