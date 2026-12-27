package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The HTML a preview shows, against the HTML an export writes.
 */
class PreviewRenderingTest {

    private static final String DOCUMENT_PATH = "document.adoc";

    private static final Pattern MARK = Pattern.compile(" class=\"adocent-mark-\\d+\"| adocent-mark-\\d+");

    private static final String DOCUMENT = """
        = Preview Policy

        == Content

        The first paragraph.

        include::parts/included.adoc[]

        image::picture.png[A picture]

        [cols="1,1",options="header"]
        |===
        |Detail |Value
        |Name |The name.
        |Contact |The contact.
        |===

        == About the Document

        The private instructions.
        """;

    private static final String IMAGE_USES = """
        = Preview Policy

        == Content

        See image:picture.png[Inline] here.

        include::parts/included.adoc[]

        ----
        image::picture.png[Notation]
        ----

        == About the Document

        The private instructions.
        """;

    /*
     * The line the paragraph of the About section starts at in the document below.
     */
    private static final int ABOUT_PARAGRAPH = 20;

    /*
     * The lines the table of the document below starts at and its last row stands at.
     */
    private static final int TABLE = 12;

    private static final int LAST_ROW = 15;

    /*
     * The line the second paragraph of the included file starts at.
     */
    private static final int SECOND_INCLUDED = 3;

    /*
     * The included file ends on its last paragraph, written on one line as every paragraph of a
     * document following the writing guideline is. The converter reports such a paragraph at the
     * include directive rather than in the file.
     */
    private static final String INCLUDED = """
        The included paragraph.

        A second included paragraph.
        """;

    private static final String SELECTING = """
        = Selected Parts

        include::parts/tagged.adoc[tag=kept]

        include::parts/pictured.adoc[]
        """;

    private static final String TAGGED = """
        // tag::kept[]
        The kept paragraph.
        // end::kept[]
        The left paragraph.
        """;

    private static final String PICTURED = """
        The paragraph above the picture.

        image::picture.png[A picture]
        """;

    /*
     * The lines the two include directives of the selecting document stand at.
     */
    private static final int TAGGED_DIRECTIVE = 3;

    private static final int PICTURED_DIRECTIVE = 5;

    @Test
    @SneakyThrows
    void showsWhatTheHtmlExportWritesOnceTheMarksAreTakenAway(@TempDir Path root) {
        SafePath input = written(root);
        String previewed = this.run(root, input).previewed().html();
        this.run(root, input).produced(List.of(OutputFormat.HTML), OutputPlacement.beside());
        assertEquals(Files.readString(root.resolve("document.html")), MARK.matcher(previewed).replaceAll(""));
    }

    @Test
    @SneakyThrows
    void writesNothingIntoTheProjectRepository(@TempDir Path root) {
        SafePath input = written(root);
        this.run(root, input).previewed();
        assertFalse(Files.exists(root.resolve("document.html")));
        assertFalse(Files.exists(root.resolve("document.html.part")));
    }

    @Test
    void namesTheDocumentAndEveryFileItPullsIn(@TempDir Path root) {
        SafePath input = written(root);
        assertEquals(
            List.of(DOCUMENT_PATH, "parts/included.adoc", "picture.png"),
            this.run(root, input).previewed().files()
        );
    }

    @Test
    void namesEachImageWithEveryMacroShowingIt(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written("parts/included.adoc", "image::picture.png[Again]\n");
        workspace.carried("picture.png");
        SafePath input = workspace.written(IMAGE_USES);
        assertEquals(
            List.of(
                new PreviewPicture(
                    "picture.png",
                    List.of(new PreviewMark(DOCUMENT_PATH, 5), new PreviewMark("parts/included.adoc", 1))
                )
            ),
            this.run(root, input).previewed().pictures()
        );
    }

    @Test
    void handsOverTheParseOfTheDocumentItRendered(@TempDir Path root) {
        SafePath input = written(root);
        ParsedDocument parsed = this.run(root, input).previewed().parsed();
        assertEquals(Path.of(DOCUMENT_PATH), parsed.document().input());
    }

    @Test
    void marksEveryBlockOfAnIncludedFileWithThatFileAndItsLine(@TempDir Path root) {
        SafePath input = written(root);
        PreviewRendering rendering = this.run(root, input).previewed();
        int first = rendering.marks().indexOf(new PreviewMark("parts/included.adoc", 1));
        int last = rendering.marks().indexOf(new PreviewMark("parts/included.adoc", SECOND_INCLUDED));
        assertTrue(first >= 0 && last > first, rendering.marks().toString());
        assertTrue(rendering.html().contains("paragraph adocent-mark-" + last), rendering.html());
    }

    @Test
    void marksEveryCellOfATableWithTheLineOfItsRow(@TempDir Path root) {
        SafePath input = written(root);
        PreviewRendering rendering = this.run(root, input).previewed();
        int table = rendering.marks().indexOf(new PreviewMark(DOCUMENT_PATH, TABLE));
        int cell = rendering.marks().indexOf(new PreviewMark(DOCUMENT_PATH, LAST_ROW));
        assertTrue(table >= 0 && cell > table, rendering.marks().toString());
        assertEquals(2, rendering.marks().stream().filter(new PreviewMark(DOCUMENT_PATH, LAST_ROW)::equals).count());
        assertTrue(rendering.html().contains("halign-left adocent-mark-" + cell + " valign-top"), rendering.html());
    }

    /*
     * Neither a selected part of a file nor a block holding no lines of its own can be traced back
     * from the file alone, so the converter's report stands for both.
     */
    @Test
    void leavesTheReportedPlaceOfATailItCannotTraceBack(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written("parts/tagged.adoc", TAGGED);
        workspace.written("parts/pictured.adoc", PICTURED);
        workspace.carried("picture.png");
        SafePath input = workspace.written(SELECTING);
        List<PreviewMark> marks = this.run(root, input).previewed().marks();
        assertTrue(marks.contains(new PreviewMark(DOCUMENT_PATH, TAGGED_DIRECTIVE)), marks.toString());
        assertTrue(marks.contains(new PreviewMark(DOCUMENT_PATH, PICTURED_DIRECTIVE)), marks.toString());
        assertTrue(marks.contains(new PreviewMark("parts/pictured.adoc", 1)), marks.toString());
    }

    @Test
    void keepsTheMarksOfASectionTheExportLeavesOut(@TempDir Path root) {
        SafePath input = written(root);
        PreviewRendering rendering = this.run(root, input).previewed();
        int position = rendering.marks().indexOf(new PreviewMark(DOCUMENT_PATH, ABOUT_PARAGRAPH));
        assertTrue(position >= 0, rendering.marks().toString());
        assertFalse(rendering.html().contains("adocent-mark-" + position + "\""), rendering.html());
        assertFalse(rendering.html().contains("The private instructions."), rendering.html());
    }

    private static SafePath written(Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written("parts/included.adoc", INCLUDED);
        workspace.carried("picture.png");
        return workspace.written(DOCUMENT);
    }

    private ConversionRun run(Path root, SafePath input) {
        return new ConversionRun(ProjectRuleSet.of(root), input);
    }
}
