package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.box.BlockBox;
import eu.ciechanowiec.adocent.convert.docx.box.BlockBoxes;
import eu.ciechanowiec.adocent.convert.docx.box.BoxBoundary;
import eu.ciechanowiec.adocent.convert.docx.box.ExampleRole;
import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.PageArea;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * What the DOCX writer wrote retains its content while recognized examples acquire editable enclosures.
 */
class ExampleBoxesTest {

    private static final String DOCUMENT = "word/document.xml";

    private static final String RELATIONSHIPS = "word/_rels/document.xml.rels";

    private static final String FOOTNOTES = "word/footnotes.xml";

    private static final int WIDE = 9000;

    private static final int NARROW = 100;

    private static final String CELL = "w:tc";

    private static final String ATTACHED = "attached-examples";

    private static final String TABLE = "w:tbl";

    private static final int PARENT_INDENT = 540;

    private static final Pattern RED = Pattern.compile("w:fill=\"FDECEA\"");

    private static final Pattern GREEN = Pattern.compile("w:fill=\"E6F4EA\"");

    private static final Pattern SPLIT_ALLOWED = Pattern.compile("<w:cantSplit w:val=\"0\"");

    private static final Pattern KEPT_NEXT = Pattern.compile("<w:keepNext");

    private static final Pattern SIZED = Pattern.compile("<w:sz w:val=\"19\"");

    private static final Pattern KEPT_LINES = Pattern.compile("<w:keepLines");

    @Test
    void enclosesBothRolesIncludingNestedAndUntitledExamples(@TempDir Path root) {
        String written = new ConversionFixture(root).formatted().text(DOCUMENT);
        assertEquals(2, RED.matcher(written).results().count());
        assertEquals(3, GREEN.matcher(written).results().count());
        assertEquals("FDECEA", fill(paragraph(written, "First bad paragraph")));
        assertEquals("E6F4EA", fill(paragraph(written, "Correct prose.")));
        assertEquals("FDECEA", fill(paragraph(written, "Inner bad prose.")));
        assertEquals("E6F4EA", fill(paragraph(written, "Untitled green prose.")));
        assertEquals(2, tableDepth(paragraph(written, "Inner bad prose.").paragraph()));
        assertEquals(2, tableDepth(paragraph(written, "An example within").paragraph()));
        assertTrue(written.contains("w:color=\"D9534F\""), written);
        assertTrue(written.contains("w:color=\"28A745\""), written);
        assertFalse(written.contains("adocentbox"), written);
        // Five examples and the two blocks of code inside them, each written into a cell of its own.
        assertEquals(7, SPLIT_ALLOWED.matcher(written).results().count());
        assertEquals(
            1, paragraph(written, "First bad paragraph").paragraph()
                .getElementsByTagName("w:keepLines").getLength()
        );
    }

    @Test
    void preservesTextLinksFootnotesListsAndLiteralMarkup(@TempDir Path root) {
        Path path = new ConversionFixture(root).archive();
        DocxArchive original = DocxArchive.read(path);
        new ConversionFixture(root).intermediate().formatting(path).applied();
        DocxArchive written = DocxArchive.read(path);
        // The table of contents is filled with an entry for every heading, so the words are compared
        // outside it.
        assertEquals(
            text(ConversionFixture.body(original.text(DOCUMENT))), text(ConversionFixture.body(written.text(DOCUMENT)))
        );
        assertEquals(original.text(RELATIONSHIPS), written.text(RELATIONSHIPS));
        // A footnote is separated from its own number by a tab rather than by the space the
        // converter writes, so the words of the note are compared across that one substitution.
        assertEquals(separated(text(original.text(FOOTNOTES))), separated(text(written.text(FOOTNOTES))));
        String xml = written.text(DOCUMENT);
        assertEquals("", fill(paragraph(xml, "Outside before.")));
        assertEquals("", fill(paragraph(xml, "Unmarked example")));
        // A block of code stands in a box of its own, which is the one fill it is given.
        assertEquals("F6F8FA", fill(paragraph(xml, "Displayed markup stays code.")));
        assertEquals("", fill(paragraph(xml, "Outside after.")));
        assertTrue(xml.contains("w:anchor=\"destination\""), xml);
        assertTrue(xml.contains("w:name=\"destination\""), xml);
        assertTrue(xml.contains("<w:numPr>"), xml);
        assertTrue(xml.contains("<w:br"), xml);
    }

    @Test
    void disablesBoxHeaderStylingWhileRetainingAuthoredBoldAndActualTableHeaders(@TempDir Path root) {
        DocxArchive archive = new ConversionFixture(root).formatted();
        String xml = archive.text(DOCUMENT);
        Element paragraph = paragraph(xml, "First bad paragraph").paragraph();
        Node cell = paragraph.getParentNode();
        Node row = cell.getParentNode();
        Element table = (Element) row.getParentNode();
        Element look = (Element) table.getElementsByTagName("w:tblLook").item(0);
        assertEquals("0", look.getAttribute("w:firstRow"));
        assertEquals("0", look.getAttribute("w:firstColumn"));
        assertEquals("0600", look.getAttribute("w:val"));
        assertEquals(1, paragraph.getElementsByTagName("w:b").getLength());
        assertEquals(0, paragraph(xml, "Second bad paragraph").paragraph().getElementsByTagName("w:b").getLength());
        assertTrue(xml.contains("<w:tblLook w:firstRow=\"1\""), xml);
        assertTrue(archive.text("word/styles.xml").contains("<w:tblStylePr w:type=\"firstRow\">"));
    }

    @Test
    void keepsCaptionsOutsideAndWithTheirBoxesAndFitsTablesInCells(@TempDir Path root) {
        String xml = new ConversionFixture(root).formatted().text(DOCUMENT);
        CodeBlockArea caption = paragraph(xml, "A freely named caption");
        assertEquals(0, tableDepth(caption.paragraph()));
        assertEquals(1, caption.paragraph().getElementsByTagName("w:keepNext").getLength());
        CodeBlockArea tableCell = paragraph(xml, "An example within");
        assertTrue(tableCell.width() > 0 && tableCell.width() < PageArea.usable() / 2);
        CodeBlockArea outer = paragraph(xml, "Correct prose.");
        CodeBlockArea inner = paragraph(xml, "Inner bad prose.");
        assertTrue(inner.width() < outer.width());
    }

    @Test
    void alignsAttachedBackgroundsWithParentTextWithoutRepeatingItsIndentation(@TempDir Path root) {
        String xml = new ConversionFixture(root, ATTACHED).formatted().text(DOCUMENT);
        CodeBlockArea parent = paragraph(xml, "First-level parent text.");
        assertEquals(PARENT_INDENT, left(parent));
        for (String body : List.of("Red example body.", "Green example body.", "Nested example body.")) {
            CodeBlockArea paragraph = paragraph(xml, body);
            Element table = table(paragraph.paragraph());
            Element width = (Element) table.getElementsByTagName("w:tblW").item(0);
            Element alignment = (Element) table.getElementsByTagName("w:jc").item(0);
            String parentText = body.startsWith("Nested") ? "Nested parent text." : "First-level parent text.";
            assertEquals(
                PageArea.usable() - left(paragraph(xml, parentText)),
                Integer.parseInt(width.getAttribute("w:w")), body
            );
            assertEquals("left", alignment.getAttribute("w:val"), body);
            Element indent = (Element) table.getElementsByTagName("w:tblInd").item(0);
            Element margin = (Element) table.getElementsByTagName("w:tblCellMar").item(0);
            Element padding = (Element) margin.getElementsByTagName("w:left").item(0);
            assertEquals(
                left(paragraph(xml, parentText)),
                Integer.parseInt(indent.getAttribute("w:w")) - Integer.parseInt(padding.getAttribute("w:w")), body
            );
            assertEquals(0, left(paragraph), body);
        }
        assertEquals(PARENT_INDENT, left(paragraph(xml, "Attached red")));
        assertEquals(PARENT_INDENT, left(paragraph(xml, "First cell step.")));
        assertTrue(left(paragraph(xml, "First bullet inside")) > 0);
        assertEquals(0, left(paragraph(xml, "Independent example body.")));
    }

    @Test
    void alignsNestedBoxesWithinTheirActualParentCell(@TempDir Path root) {
        String xml = new ConversionFixture(root, ATTACHED).formatted().text(DOCUMENT);
        CodeBlockArea parent = paragraph(xml, "Inner numbered parent.");
        CodeBlockArea body = paragraph(xml, "Inner example body.");
        Element width = (Element) table(body.paragraph()).getElementsByTagName("w:tblW").item(0);
        assertEquals(parent.width() - left(parent), Integer.parseInt(width.getAttribute("w:w")));
        assertEquals(0, left(body));
        assertEquals(2, tableDepth(body.paragraph()));
    }

    @Test
    void leavesUnmarkedDocumentsUnchangedAndRejectsLostBoundaries() {
        String unmarked = "<w:p><w:r><w:t>Good example</w:t></w:r></w:p>";
        assertEquals(unmarked, new BlockBoxes(List.of()).applied(unmarked));
        BoxBoundary boundary = new BoxBoundary("absent", ExampleRole.in("good-example").orElseThrow().look(), false);
        assertThrows(FailedRunException.class, () -> new BlockBoxes(List.of(boundary)).applied(unmarked));
    }

    @Test
    void refusesReversedBoundariesAndUnmeasurableCells() {
        BoxBoundary boundary = new BoxBoundary("box", ExampleRole.in("bad-example").orElseThrow().look(), false);
        String reversed = "<w:body>" + marker(boundary.closing()) + marker(boundary.opening()) + "</w:body>";
        assertThrows(FailedRunException.class, () -> new BlockBoxes(List.of(boundary)).applied(reversed));
        String cell = "<w:tbl><w:tr><w:tc>" + marker(boundary.opening()) + marker(boundary.closing())
            + "</w:tc></w:tr></w:tbl>";
        assertThrows(FailedRunException.class, () -> new BlockBoxes(List.of(boundary)).applied(cell));
    }

    @Test
    void keepsALabelAlreadyKeptWithItsBoxAndSizedAsItWasWritten() {
        BoxBoundary boundary = new BoxBoundary("box", ExampleRole.in("good-example").orElseThrow().look(), true);
        String label = "<w:p><w:pPr><w:keepNext /></w:pPr><w:r><w:rPr><w:sz w:val=\"19\" />"
            + "<w:szCs w:val=\"19\" /></w:rPr><w:t>Labelled.</w:t></w:r></w:p>";
        String body = "<w:p><w:r><w:t>Boxed.</w:t></w:r></w:p>";
        String written = new BlockBoxes(List.of(boundary)).applied(
            "<w:body>" + label + marker(boundary.opening()) + body + marker(boundary.closing()) + "</w:body>"
        );
        assertEquals(1, KEPT_NEXT.matcher(written).results().count());
        assertEquals(1, SIZED.matcher(written).results().count());
        assertEquals(List.of("Labelled.", "Boxed."), text(written));
    }

    @Test
    void retainsRelativeTableWidthsAndTerminatesAnEmptyEnclosure() {
        BlockBox box = new BlockBox(ExampleRole.in("good-example").orElseThrow().look(), WIDE);
        String relative = "<w:tbl><w:tblPr><w:tblW w:w=\"5000\" w:type=\"pct\" /></w:tblPr>"
            + "<w:tr><w:tc><w:p /></w:tc></w:tr></w:tbl>";
        String written = box.around(relative);
        assertTrue(written.contains("<w:tblW w:w=\"5000\" w:type=\"pct\" />"));
        assertTrue(box.around("").contains("</w:p></w:tc>"));
        assertTrue(new BlockBox(box.look(), NARROW).around("").contains("<w:left w:w=\"25\""));
    }

    @Test
    void keepsParagraphLinesWithoutDuplicatingOrReorderingPaginationProperties() {
        BlockBox box = new BlockBox(ExampleRole.in("good-example").orElseThrow().look(), WIDE);
        String first = "<w:p><w:pPr><w:keepNext /></w:pPr><w:r><w:t>First.</w:t></w:r></w:p>";
        String second = "<w:p><w:r><w:t>Second.</w:t></w:r></w:p>";
        String third = "<w:p><w:pPr><w:keepLines /></w:pPr><w:r><w:t>Third.</w:t></w:r></w:p>";
        String written = box.around(first + second + third);
        assertTrue(written.contains("<w:pPr><w:keepNext /><w:keepLines /><w:spacing"));
        assertEquals(3, KEPT_LINES.matcher(written).results().count());
        assertEquals(List.of("First.", "Second.", "Third."), text("<w:body>" + written + "</w:body>"));
    }

    private static String marker(String name) {
        return "<w:p><w:bookmarkStart w:name=\"" + name + "\" /></w:p>";
    }

    private static CodeBlockArea paragraph(String xml, String content) {
        return CodeBlockArea.in(xml).stream().filter(area -> area.text().contains(content)).findFirst().orElseThrow();
    }

    private static List<String> separated(List<String> notes) {
        return notes.stream().map(note -> note.replace('\t', ' ')).toList();
    }

    private static List<String> text(String xml) {
        return CodeBlockArea.in(xml).stream().map(CodeBlockArea::text).filter(value -> !value.isEmpty()).toList();
    }

    private static String fill(CodeBlockArea area) {
        return fill(area.paragraph());
    }

    private static String fill(Node node) {
        if (node instanceof Element element && CELL.equals(element.getTagName())) {
            Element shading = (Element) element.getElementsByTagName("w:shd").item(0);
            return shading.getAttribute("w:fill");
        }
        return Optional.ofNullable(node.getParentNode()).map(ExampleBoxesTest::fill).orElse("");
    }

    private static int tableDepth(Node node) {
        return ("w:tbl".equals(node.getNodeName()) ? 1 : 0)
            + Optional.ofNullable(node.getParentNode()).map(ExampleBoxesTest::tableDepth).orElse(0);
    }

    private static int left(CodeBlockArea paragraph) {
        return Optional.ofNullable(paragraph.paragraph().getElementsByTagName("w:ind").item(0))
            .map(Element.class::cast).map(value -> value.getAttribute("w:left"))
            .filter(value -> !value.isEmpty()).map(Integer::valueOf).orElse(0);
    }

    private static Element table(Node node) {
        return TABLE.equals(node.getNodeName()) ? (Element) node
            : table(Optional.ofNullable(node.getParentNode()).orElseThrow());
    }
}
