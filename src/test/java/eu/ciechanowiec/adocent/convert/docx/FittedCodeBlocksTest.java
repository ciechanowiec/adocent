package eu.ciechanowiec.adocent.convert.docx;

import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.CHARACTER;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.FONT;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.SIZE;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.STYLES;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.cell;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.document;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.fit;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.paragraph;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.sizes;
import static eu.ciechanowiec.adocent.convert.docx.code.CodeBlockFixture.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.code.CodeStyles;
import eu.ciechanowiec.adocent.convert.docx.code.FittedCodeBlocks;
import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevel;
import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Wide editable code fitted as whole blocks, including the writing guideline's three-column diagram.
 */
class FittedCodeBlocksTest {

    private static final int DIAGRAM_LINES = 13;

    private static final int WIDE_COLUMNS = 100;

    private static final int DIAGRAM_COLUMNS = 79;

    /*
     * A line nine points of the code font fit in the column of a list continuation and only eight
     * and a half fit in the box the block is written into.
     */
    private static final int BOXED_COLUMNS = 77;

    private static final int EXCESSIVE_COLUMNS = 160;

    private static final int CELL_COLUMNS = 60;

    private static final int INNER_COLUMNS = 45;

    private static final int INDENT = 1080;

    private static final int HANGING = 360;

    private static final int ENTITY_GROUPS = 16;

    private static final String CHARACTER_TEXT = "x";

    private static final String LAST_LINE = "\nend";

    private static final String EIGHT_POINTS = "16";

    @Test
    @SneakyThrows
    void fitsTheGuidelineDiagramAtOneSizeAndPreservesEveryCharacter(@TempDir Path root) {
        String diagram = Files.readString(ConvertWorkspace.at(root).carried("wide-diagram.txt").value())
            .stripTrailing();
        String original = document(paragraph(diagram, "<w:ind w:left=\"540\" />"));
        String fitted = fit(original);
        assertEquals(diagram, CodeBlockArea.in(fitted).getFirst().text());
        assertEquals(List.of("19"), sizes(fitted).stream().distinct().toList());
        assertEquals(DIAGRAM_LINES, sizes(fitted).size());
        assertEquals(fitted, fit(fitted));
    }

    @Test
    void leavesNarrowBlocksAndProseByteIdenticalBesideAWideBlock() {
        String narrow = paragraph("+---+\n| A |\n+---+", "");
        String prose = "<w:p><w:r><w:t>" + "word ".repeat(WIDE_COLUMNS) + "</w:t></w:r></w:p>";
        String wide = paragraph(CHARACTER_TEXT.repeat(WIDE_COLUMNS) + LAST_LINE, "");
        String fitted = fit(document(narrow + "<w:p />" + prose + wide));
        assertTrue(fitted.contains(narrow + "<w:p />" + prose), fitted);
        assertEquals(List.of(EIGHT_POINTS, EIGHT_POINTS), sizes(fitted));
    }

    @Test
    void appliesTheSingleLineFloorWithoutCountingATrailingBreakAsAnotherLine() {
        String single = paragraph(CHARACTER_TEXT.repeat(WIDE_COLUMNS), "");
        String trailing = paragraph(CHARACTER_TEXT.repeat(WIDE_COLUMNS) + "\n", "");
        String gentle = paragraph(CHARACTER_TEXT.repeat(DIAGRAM_COLUMNS), "");
        String fitted = fit(document(single + trailing + gentle));
        assertTrue(fitted.contains(single + trailing), fitted);
        assertEquals(List.of("20"), sizes(fitted));
    }

    @Test
    void retainsBlocksThatWouldNeedToBecomeUnreadablySmall() {
        String original = document(paragraph(CHARACTER_TEXT.repeat(EXCESSIVE_COLUMNS) + LAST_LINE, ""));
        assertEquals(original, fit(original));
    }

    @Test
    void subtractsBothParagraphIndents() {
        String fitted = fit(
            document(
                paragraph(
                    CHARACTER_TEXT.repeat(DIAGRAM_COLUMNS) + LAST_LINE,
                    "<w:ind w:left=\"540\" w:right=\"540\" />"
                )
            )
        );
        assertEquals(List.of("17", "17"), sizes(fitted));
    }

    @Test
    void distinguishesTabStopDefinitionsFromTabsInTheBlockText() {
        String stops = "<w:tabs><w:tab w:val=\"left\" w:pos=\"720\" /></w:tabs>";
        String text = CHARACTER_TEXT.repeat(DIAGRAM_COLUMNS) + LAST_LINE;
        String original = document(paragraph(text, stops));
        String fitted = fit(original);
        assertEquals(text, CodeBlockArea.in(original).getFirst().text());
        assertEquals(List.of("20", "20"), sizes(fitted));
        assertTrue(fitted.contains(stops), fitted);
        String literal = original.replace("</w:rPr><w:t", "</w:rPr><w:tab /><w:t");
        assertEquals(literal, fit(literal));
    }

    @Test
    void usesNumberingIndentWhenTheParagraphHasNoDirectIndent() {
        String listed = paragraph(
            CHARACTER_TEXT.repeat(DIAGRAM_COLUMNS) + LAST_LINE,
            "<w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"7\" /></w:numPr>"
        );
        NumberingLevels levels = new NumberingLevels(Map.of("7", List.of(new NumberingLevel(INDENT, HANGING))));
        String fitted = new FittedCodeBlocks(levels, new CodeStyles(STYLES)).applied(document(listed));
        assertEquals(List.of("17", "17"), sizes(fitted));
    }

    @Test
    void fitsWithinTheCellAfterSubtractingItsMargins() {
        String block = paragraph(CHARACTER_TEXT.repeat(CELL_COLUMNS) + LAST_LINE, "");
        String fitted = fit(document(table(cell(block, "4600", ""), "")));
        assertEquals(List.of("13", "13"), sizes(fitted));
        assertEquals(CHARACTER_TEXT.repeat(CELL_COLUMNS) + LAST_LINE, CodeBlockArea.in(fitted).getFirst().text());
    }

    @Test
    void readsMergedGridColumnsAndTheColumnsBeforeTheCell() {
        String block = paragraph(CHARACTER_TEXT.repeat(INNER_COLUMNS) + LAST_LINE, "");
        String grid = "<w:tblGrid><w:gridCol w:w=\"1000\" /><w:gridCol w:w=\"2000\" />"
            + "<w:gridCol w:w=\"2300\" /></w:tblGrid>";
        String merged = "<w:tc><w:tcPr><w:gridSpan w:val=\"2\" /></w:tcPr>" + block + "</w:tc>";
        String table = table("<w:tc><w:p /></w:tc>" + merged, "")
            .replace("</w:tblPr>", "</w:tblPr>" + grid);
        assertEquals(List.of(EIGHT_POINTS, EIGHT_POINTS), sizes(fit(document(table))));
    }

    @Test
    void readsOmittedLeadingColumnsAndRetainsCellsPastTheGrid() {
        String block = paragraph(CHARACTER_TEXT.repeat(INNER_COLUMNS) + LAST_LINE, "");
        String grid = "<w:tblGrid><w:gridCol w:w=\"1000\" /><w:gridCol w:w=\"4300\" /></w:tblGrid>";
        String table = table("<w:tc><w:tcPr />" + block + "</w:tc>", "")
            .replace("</w:tblPr>", "</w:tblPr>" + grid)
            .replace("<w:tr>", "<w:tr><w:trPr><w:gridBefore w:val=\"1\" /></w:trPr>");
        assertEquals(List.of(EIGHT_POINTS, EIGHT_POINTS), sizes(fit(document(table))));
        String beyond = document(table.replace("w:gridBefore w:val=\"1\"", "w:gridBefore w:val=\"3\""));
        assertEquals(beyond, fit(beyond));
    }

    @Test
    void readsCellOverridesAndTableMarginsFromTheNearestTable() {
        String block = paragraph(CHARACTER_TEXT.repeat(INNER_COLUMNS) + LAST_LINE, "");
        String tableMargins = "<w:tblCellMar><w:left w:w=\"500\" /><w:right w:w=\"500\" /></w:tblCellMar>";
        String cellMargins = "<w:tcMar><w:left w:w=\"200\" /></w:tcMar>";
        String inner = table(cell(block, "4600", cellMargins), tableMargins);
        String outer = table(cell(inner + "<w:p />", "8000", ""), "");
        assertEquals(List.of("15", "15"), sizes(fit(document(outer))));
    }

    @Test
    void leavesCellsWithoutAbsoluteWidthsAndBlocksWithoutRoomAlone() {
        String block = paragraph(CHARACTER_TEXT.repeat(WIDE_COLUMNS) + LAST_LINE, "");
        String unknown = table(cell(block, "4600", "").replace("dxa", "pct"), "");
        String noWidth = table("<w:tc><w:tcPr />" + block + "</w:tc>", "");
        String offPage = paragraph(CHARACTER_TEXT.repeat(WIDE_COLUMNS), "<w:ind w:left=\"10000\" />");
        String original = document(unknown + noWidth + offPage);
        assertEquals(original, fit(original));
    }

    @Test
    void decodesEntitiesBeforeMeasuringWithoutRewritingTheirSpelling() {
        String original = document(paragraph("&amp;&lt;&gt;&quot;&apos;".repeat(ENTITY_GROUPS) + LAST_LINE, ""));
        String fitted = fit(original);
        assertEquals(List.of("20", "20"), sizes(fitted));
        assertTrue(fitted.contains("&amp;&lt;&gt;&quot;&apos;".repeat(ENTITY_GROUPS)), fitted);
        assertEquals("&<>\"'".repeat(ENTITY_GROUPS) + LAST_LINE, CodeBlockArea.in(fitted).getFirst().text());
    }

    @Test
    void retainsUnsupportedTextAndEmptyBlocks() {
        String wide = CHARACTER_TEXT.repeat(WIDE_COLUMNS);
        String original = document(
            paragraph(wide + "\ną", "") + paragraph(wide + "\n\t", "")
                + paragraph("", "") + paragraph("\r", "")
        );
        assertEquals(original, fit(original));
    }

    @Test
    void preservesHighlightingAndBookmarksWhileReplacingDirectSizes() {
        String decorated = CHARACTER + SIZE + "<w:szCs w:val=\"22\" /><w:color w:val=\"008000\" /><w:b />";
        String block = paragraph(CHARACTER_TEXT.repeat(WIDE_COLUMNS) + LAST_LINE, "").replace(CHARACTER, decorated)
            .replace("</w:pPr>", "</w:pPr><w:bookmarkStart w:id=\"8\" w:name=\"code\" />");
        String fitted = fit(document(block));
        assertEquals(List.of(EIGHT_POINTS, EIGHT_POINTS), sizes(fitted));
        assertFalse(fitted.contains(SIZE), fitted);
        assertTrue(fitted.contains("<w:color w:val=\"008000\" /><w:b />"), fitted);
        assertTrue(fitted.contains("<w:bookmarkStart w:id=\"8\" w:name=\"code\" />"), fitted);
    }

    @Test
    void addsPropertiesToBareRunsAndEmptyPropertiesWithoutChangingBreaks() {
        String styles = "<w:styles><w:style w:styleId=\"SourceCode\"><w:rPr>"
            + FONT + SIZE + "</w:rPr></w:style></w:styles>";
        String block = paragraph(CHARACTER_TEXT.repeat(WIDE_COLUMNS) + LAST_LINE, "")
            .replace("<w:rPr>" + CHARACTER + "</w:rPr>", "")
            .replace("<w:br />", "<w:cr />");
        String withEmpty = block.replace("<w:r>", "<w:r><w:rPr />");
        String fitted = new FittedCodeBlocks(NumberingLevels.in(""), new CodeStyles(styles))
            .applied(document(block + withEmpty));
        assertEquals(List.of(EIGHT_POINTS, EIGHT_POINTS, EIGHT_POINTS, EIGHT_POINTS), sizes(fitted));
        assertEquals(
            List.of(CHARACTER_TEXT.repeat(WIDE_COLUMNS) + LAST_LINE, CHARACTER_TEXT.repeat(WIDE_COLUMNS) + LAST_LINE),
            CodeBlockArea.in(fitted).stream().map(CodeBlockArea::text).toList()
        );
    }

    @Test
    void doesNotParseDocumentsThatContainNoCodeStyle() {
        String original = document("<w:p><w:r><w:t>Prose</w:t></w:r></w:p>");
        assertEquals(original, fit(original));
    }

    @Test
    void refusesExternalEntitiesInTheDocumentPart() {
        String original = "<!DOCTYPE document [<!ENTITY secret SYSTEM \"file:///missing\">]>"
            + document(paragraph("&secret;", ""));
        assertThrows(FailedRunException.class, () -> fit(original));
    }

    @Test
    void appliesFittingThroughTheArchiveFormattingPipeline(@TempDir Path root) {
        Path path = ConversionFixture.skeleton(root);
        String block = paragraph(CHARACTER_TEXT.repeat(BOXED_COLUMNS) + LAST_LINE, "<w:ind w:left=\"540\" />");
        DocxArchive original = DocxArchive.read(path).with("word/document.xml", document(block));
        original.writtenTo(path);
        new DocxFormatting(path).applied();
        DocxArchive fitted = DocxArchive.read(path);
        // The pipeline writes a block into a box before it fits one, so the block is fitted to
        // the cell of that box rather than to the column it was written in, and loses the half point
        // the padding of the box costs: the column would take nine points of the code font of the
        // carried reference.
        assertEquals(List.of("17", "17"), sizes(fitted.text("word/document.xml")));
        assertEquals(original.text("word/fontTable.xml"), fitted.text("word/fontTable.xml"));
    }
}
