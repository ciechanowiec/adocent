package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.MatchResult;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Captions follow table geometry without changing their text or nearby ordinary paragraphs.
 */
class AlignedTableCaptionsTest {

    private static final String DOCUMENT = "word/document.xml";

    private static final String NUMBERING = "word/numbering.xml";

    private static final String CAPTION = "<w:p><w:pPr><w:pStyle w:val=\"Caption\" /></w:pPr>"
        + "<w:r><w:rPr><w:i /></w:rPr><w:t>Service inventory</w:t></w:r></w:p>";

    private static final String TABLE = "<w:tbl><w:tblPr><w:tblW w:w=\"0\" w:type=\"auto\" />%s</w:tblPr>"
        + "<w:tblGrid><w:gridCol w:w=\"1000\" /></w:tblGrid>"
        + "<w:tr><w:tc><w:tcPr /><w:p><w:r><w:t>Host</w:t></w:r></w:p></w:tc></w:tr></w:tbl>";

    @Test
    @SneakyThrows
    void formatsAnActualPandocTableCaptionAndRetainsTheListContinuation(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Path target = workspace.carried("pandoc.docx").value();
        // Pandoc 3.10 wrote these parts from a titled DocBook table inside an ordered list,
        // after EmphasizedBlockLabels marked its title. The continuation follows that table.
        String original = Files.readString(workspace.carried("table-caption-pandoc.xml").value());
        String numbering = Files.readString(workspace.carried("table-caption-numbering.xml").value());
        DocxArchive.read(target).with(DOCUMENT, original).with(NUMBERING, numbering).writtenTo(target);
        new DocxFormatting(target).applied();
        String written = DocxArchive.read(target).text(DOCUMENT);
        String caption = paragraph(written, "Service inventory");
        assertTrue(caption.contains("<w:pStyle w:val=\"TableCaption\" />"), caption);
        assertTrue(caption.contains("<w:ind w:left=\"720\" />"), caption);
        assertTrue(caption.contains("<w:i />"), caption);
        assertFalse(caption.contains("<w:spacing"), caption);
        assertFalse(written.contains("adocentlabel"), written);
        String continuation = paragraph(written, "Additional service information.");
        assertTrue(continuation.contains("<w:ind w:left=\"540\" />"), continuation);
        assertFalse(continuation.contains("<w:numPr>"), continuation);
        assertEquals(WordRun.text(original), WordRun.text(written));
    }

    private static String paragraph(String xml, String text) {
        return WordTable.paragraphs().matcher(xml).results().map(MatchResult::group)
            .filter(value -> WordRun.text(value).equals(text)).findFirst().orElseThrow();
    }

    @Test
    void alignsAnIndependentCaptionWithTheUnindentedTable() {
        String written = new AlignedTableCaptions().applied(CAPTION + TABLE.formatted(""));
        assertTrue(written.contains("<w:pStyle w:val=\"TableCaption\" />"), written);
        assertTrue(written.contains("<w:ind w:left=\"0\" />"), written);
        assertTrue(written.endsWith(TABLE.formatted("")), written);
    }

    @Test
    void alignsCaptionsWithTheVisibleTableEdgeAtEachListDepth() {
        AlignedTableCaptions captions = new AlignedTableCaptions();
        FittedTableWidths widths = new FittedTableWidths();
        for (String left : new String[] {"720", "1440", "2160"}) {
            String input = CAPTION + TABLE.formatted("<w:tblInd w:w=\"" + left + "\" w:type=\"dxa\" />");
            String captioned = captions.applied(input);
            String fitted = widths.applied(captioned);
            assertTrue(fitted.contains("<w:ind w:left=\"" + left + "\" />"), fitted);
            assertEquals(WordRun.text(input), WordRun.text(fitted));
            assertTrue(fitted.contains("<w:i />"), fitted);
        }
    }

    @Test
    void preservesTheCaptionGapFromTheReferenceStyle() {
        String input = CAPTION + TABLE.formatted("");
        String captioned = new AlignedTableCaptions().applied(input);
        assertEquals(captioned, new SymmetricTableMargins().applied(captioned));
    }

    @Test
    void leavesAnOrdinaryParagraphAboveAnUntitledTable() {
        String input = CAPTION.replace("w:val=\"Caption\"", "w:val=\"BodyText\"") + TABLE.formatted("");
        assertEquals(input, new AlignedTableCaptions().applied(input));
    }

    @Test
    void leavesACaptionWithoutAnAdjacentTable() {
        assertEquals(CAPTION, new AlignedTableCaptions().applied(CAPTION));
    }

    @Test
    void replacesAnExistingCaptionIndentAndKeepsItsInlineLink() {
        String caption = CAPTION.replace("Caption", "TableCaption")
            .replace("</w:pPr>", "<w:ind w:left=\"500\" w:hanging=\"200\" /></w:pPr>")
            .replace("<w:r>", "<w:hyperlink w:anchor=\"inventory\"><w:r>")
            .replace("</w:r>", "</w:r></w:hyperlink>");
        String written = new AlignedTableCaptions().applied(caption + TABLE.formatted(""));
        assertTrue(written.contains("<w:ind w:left=\"0\" />"), written);
        assertFalse(written.contains("w:hanging"), written);
        assertTrue(written.contains("<w:hyperlink w:anchor=\"inventory\">"), written);
    }
}
