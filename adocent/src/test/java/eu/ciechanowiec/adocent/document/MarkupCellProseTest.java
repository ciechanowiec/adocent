package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A cell written in the markup itself carries blocks of its own, and each of them is one piece of prose. A
 * cell holding a list therefore yields one paragraph per item, placed at the line the item was
 * written on, rather than one paragraph making a single sentence of the whole list. A cell written
 * as plain text stays the one paragraph it always was.
 */
class MarkupCellProseTest {

    private static final String TABLE = """
        = Notes

        [cols="1,3"]
        |===
        |Item |Detail

        |2
        a|The cell opens with a sentence of its own.

        * the first cell item
        * the second cell item
        |===
        """;

    /*
     * The lines of the sources each piece of cell prose is written on: the two header cells share
     * the line of the header row, then the item cell, the opening sentence of the markup cell, and
     * one line for each item of the list inside it.
     */
    private static final List<Integer> WRITTEN_AT = List.of(5, 5, 7, 8, 10, 11);

    private static final String PLAIN = """
        = Notes

        [cols="1,3"]
        |===
        |Item |Detail

        |2 |The cell carries one stretch of text.
        |===
        """;

    @Test
    void readsEachBlockOfAMarkupCellAsItsOwnProse(@TempDir Path workspace) {
        assertEquals(
            List.of(
                "Item",
                "Detail",
                "2",
                "The cell opens with a sentence of its own.",
                "the first cell item",
                "the second cell item"
            ),
            cellText(workspace, TABLE)
        );
    }

    @Test
    void placesEachItemOfAMarkupCellAtItsOwnLine(@TempDir Path workspace) {
        assertEquals(
            WRITTEN_AT,
            inCells(workspace, TABLE).stream().map(found -> found.span().startLine()).toList()
        );
    }

    @Test
    void keepsEveryProseOfAMarkupCellNamingTheCellItStandsIn(@TempDir Path workspace) {
        assertTrue(
            inCells(workspace, TABLE).stream().allMatch(paragraph -> paragraph.cell().isPresent())
        );
    }

    @Test
    void readsACellOfPlainTextAsOneParagraph(@TempDir Path workspace) {
        assertEquals(
            List.of("Item", "Detail", "2", "The cell carries one stretch of text."),
            cellText(workspace, PLAIN)
        );
    }

    private static List<String> cellText(Path workspace, String document) {
        return inCells(workspace, document).stream().map(paragraph -> paragraph.text().strip()).toList();
    }

    private static List<Paragraph> inCells(Path workspace, String document) {
        return parsed(workspace, document).body()
            .paragraphs()
            .stream()
            .filter(paragraph -> paragraph.cell().isPresent())
            .toList();
    }

    @SneakyThrows
    private static Document parsed(Path workspace, String document) {
        Path written = workspace.resolve("notes.adoc");
        Files.writeString(written, document);
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(written), Language.ENGLISH).model();
    }
}
