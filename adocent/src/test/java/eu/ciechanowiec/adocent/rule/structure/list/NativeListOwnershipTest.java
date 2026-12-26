package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.structure.reading.CellLines;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Independent cells and parents retain separate native list obligations.
 */
@ParameterizedClass
@EnumSource(Language.class)
class NativeListOwnershipTest {

    private static final int SECOND_CELL_MARKER = 12;

    private final Language language;

    NativeListOwnershipTest(Language language) {
        this.language = language;
    }

    @Test
    void keepsInlineCellsIndependent(@TempDir Path root) {
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(
            "= Title\n\n[cols=\"a,a\"]\n|===\na|. same a|. same\n|===\n"
        );
        assertEquals(2, new LoneListItem().findings(document).size());
        assertEquals(
            List.of(3, SECOND_CELL_MARKER), new LoneListItem().findings(document).stream().map(
                finding -> finding.span().startColumn()
            ).toList()
        );
        assertEquals(
            List.of(1, 1), document.facts().structure().lists().stream().map(ListGroup::depth).toList()
        );
    }

    @Test
    void countsSiblingsOnlyUnderTheSameParent(@TempDir Path root) {
        assertEquals(
            2, new StructureWorkspace(root, this.language).raised(
                "= Title\n\n. Parent.\n.. Lone child.\n. Sibling.\n.. Other lone child.\n", new LoneListItem()
            ).size()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[quote]\n____\nA quotation.\n____\n\nOne body paragraph.",
            "One body paragraph.\n\n====\nAn example paragraph.\n\nAnother example paragraph.\n====",
            "One body paragraph.\n\n[cols=\"a\"]\n|===\na|One cell paragraph.\n\nAnother cell paragraph.\n|===",
            "One introduction.\n\n. First numbered paragraph.\n+\nAttached paragraph.\n. Second numbered paragraph."}
    )
    void countsOnlyDirectBodyParagraphs(String body, @TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(
                "= Title\n\n" + body + "\n", new NumberedParagraphs()
            )
        );
    }

    @Test
    void rejectsTwoPlainDirectParagraphs(@TempDir Path root) {
        assertEquals(
            2, new StructureWorkspace(root, this.language).raised(
                "= Title\n\nFirst body paragraph.\n\nSecond body paragraph.\n", new NumberedParagraphs()
            ).size()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n"})
    void requiresExtraPlusBeforeChildren(String spacing, @TempDir Path root) {
        assertEquals(
            1, new StructureWorkspace(root, this.language).raised(
                "= Title\n\n. Parent.\n+\nAn attached explanation.\n" + spacing
                    + ".. First child.\n.. Second child.\n. Sibling.\n", new ContinuationContent()
            ).size()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"+\n.. First child.\n.. Second child.\n. Sibling.", ". Sibling."})
    void acceptsExplicitAttachmentAndSameLevelSibling(String tail, @TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(
                "= Title\n\n. Parent.\n+\nAn attached explanation.\n" + tail + "\n", new ContinuationContent()
            )
        );
    }

    @Test
    void preservesOrdinaryWrappedListProse(@TempDir Path root) {
        String body
            = """
                = Title

                . The clerk reads the report. The report is ready.
                The clerk signs the \
                report. The clerk leaves.
                . The office keeps the report.
                """;
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(body);
        assertTrue(new GluedListItem().findings(document).isEmpty());
        assertTrue(
            document.document().body().listItems().getFirst().header().orElseThrow().text().contains("The clerk signs")
        );
    }

    @Test
    void doesNotLetANativeCellExemptItsNeighborsSwallowedMarker(@TempDir Path root) {
        String text
            = "= Title\n\n[cols=\"a,a\"]\n|===\na|Ordinary prose.\n. swallowed a|. native item\n. second item\n|===\n";
        assertEquals(1, new GluedListItem().findings(new StructureWorkspace(root, this.language).parsed(text)).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[sources,]]", "[[sources]"})
    @SneakyThrows
    void keepsRealProseAfterScaffoldingAcrossAnIncludeBoundary(String declaration, @TempDir Path root) {
        Files.writeString(root.resolve("scaffold.adoc"), declaration + "\n== Sources\n");
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(
            """
                = Title

                The opening is plain.

                include::scaffold.adoc[]
                This paragraph contains real prose.

                Another paragraph contains real prose.
                """
        );
        assertEquals(3, new NumberedParagraphs().findings(document).size());
        assertTrue(
            document.facts().structure().bodies().stream()
                .flatMap(body -> body.paragraphs().stream()).anyMatch(owned -> owned.lineCount() == 3)
        );
    }

    @Test
    @SneakyThrows
    void preservesMarkersInACellAcrossAnIncludedFile(@TempDir Path root) {
        Files.writeString(root.resolve("items.adoc"), "........ First item.\n........ Second item.\n");
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(
            """
                = Title

                [cols="a"]
                |===
                a|Introductory prose.

                include::items.adoc[]
                |===
                """
        );
        assertEquals(
            List.of("items.adoc:1", "items.adoc:2"), new NumberingDepth().findings(document).stream()
                .map(finding -> finding.span().path() + ":" + finding.span().startLine()).toList()
        );
    }

    @Test
    @SneakyThrows
    void keepsALaterNeighborOutsideACellThatCrossesAnInclude(@TempDir Path root) {
        Files.writeString(root.resolve("cell-items.adoc"), ". First item.\n");
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(
            """
                = Title

                [cols="a,a"]
                |===
                a|Introductory prose.

                include::cell-items.adoc[]
                . Final item. a|. Neighbor item.
                . Another neighbor.
                |===
                """
        );
        List<List<StructureLine>> cells = new CellLines(document, new StructureReading(document).lines()).all();
        assertEquals(2, cells.size());
        assertTrue(cells.getFirst().stream().noneMatch(line -> line.written().text().contains("Neighbor")));
        assertTrue(cells.get(1).stream().anyMatch(line -> line.written().text().contains("Neighbor")));
        assertEquals(". Final item.", cells.getFirst().getLast().written().text().stripTrailing());
        assertEquals(
            List.of("document.adoc:8:1", "document.adoc:8:17"), document.document().body().listItems().stream()
                .map(item -> item.span().path() + ":" + item.span().startLine() + ":" + item.span().startColumn())
                .filter(position -> position.startsWith("document.adoc:8:")).toList()
        );
        assertTrue(
            document.facts().structure().cells().getFirst().cell().span().endLine()
                < cells.getFirst().getLast().written().number()
        );
        assertEquals(List.of(), new NumberingDepth().findings(document));
    }
}
