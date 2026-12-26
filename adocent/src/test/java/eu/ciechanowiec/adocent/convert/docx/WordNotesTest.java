package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.docx.note.EndnoteStyles;
import eu.ciechanowiec.adocent.convert.docx.note.WordNoteProperties;
import eu.ciechanowiec.adocent.convert.docx.note.WordNotes;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Real Word archive parts retain their references when footnotes become native endnotes.
 */
class WordNotesTest {

    private static final String FOOTNOTES = "word/footnotes.xml";

    private static final String ENDNOTES = "word/endnotes.xml";

    private static final String DOCUMENT = "word/document.xml";

    private static final Pattern FOOTNOTE_REFERENCE = Pattern.compile("<w:footnoteReference\\b");

    private static final Pattern ENDNOTE_REFERENCE = Pattern.compile("<w:endnoteReference\\b");

    @Test
    void movesTheNotePartAndItsRelationshipsTogether(@TempDir Path root) {
        Path target = ConversionFixture.skeleton(root);
        new DocxFormatting(target).applied();
        DocxArchive original = DocxArchive.read(target);
        DocxArchive result = new WordNotes(FootnotePlacement.END).applied(original);
        assertFalse(result.carries(FOOTNOTES));
        assertTrue(result.carries(ENDNOTES));
        assertFalse(result.text(DOCUMENT).contains("<w:footnoteReference"));
        assertEquals(
            FOOTNOTE_REFERENCE.matcher(original.text(DOCUMENT)).results().count(),
            ENDNOTE_REFERENCE.matcher(result.text(DOCUMENT)).results().count()
        );
        assertTrue(result.text(DOCUMENT).contains("w:val=\"docEnd\""));
        assertTrue(result.text(DOCUMENT).contains("w:val=\"continuous\""));
        assertTrue(result.text(ENDNOTES).contains("<w:endnoteRef"));
        assertTrue(result.text("[Content_Types].xml").contains("wordprocessingml.endnotes+xml"));
        assertTrue(result.text("word/_rels/document.xml.rels").contains("/relationships/endnotes"));
        assertEquals(original.text("word/_rels/footnotes.xml.rels"), result.text("word/_rels/endnotes.xml.rels"));
        assertTrue(result.text("word/styles.xml").contains("w:styleId=\"EndnoteText\""));
        assertTrue(result.text(ENDNOTES).contains("<w:tab"));
    }

    @Test
    void pinsFloatingPlacementAndContinuousNumbering(@TempDir Path root) {
        DocxArchive original = DocxArchive.read(ConversionFixture.skeleton(root));
        DocxArchive result = new WordNotes(FootnotePlacement.FLOATING).applied(original);
        assertEquals(original.text(FOOTNOTES), result.text(FOOTNOTES));
        assertTrue(result.text(DOCUMENT).contains("w:val=\"pageBottom\""));
        assertFalse(result.text(DOCUMENT).contains("w:val=\"eachSect\""));
    }

    @Test
    void doesNotReplaceExistingEndnoteBodies(@TempDir Path root) {
        DocxArchive original = DocxArchive.read(ConversionFixture.skeleton(root))
            .with(ENDNOTES, "<w:endnotes><w:endnote w:id=\"7\">Existing body</w:endnote></w:endnotes>");
        assertThrows(FailedRunException.class, () -> new WordNotes(FootnotePlacement.END).applied(original));
    }

    @Test
    void addsNoNotePartToAnArchiveWithoutNotes() {
        DocxArchive archive = new DocxArchive(Map.of()).with(DOCUMENT, "<w:document><w:sectPr /></w:document>");
        DocxArchive result = new WordNotes(FootnotePlacement.END).applied(archive);
        assertFalse(result.carries(ENDNOTES));
        assertTrue(result.text(DOCUMENT).contains("</w:sectPr>"));
    }

    @Test
    void replacesSectionPropertiesAndRemovesConflictingSettings() {
        WordNoteProperties properties = new WordNoteProperties(FootnotePlacement.END);
        String written = "<w:footnotePr><w:numRestart w:val=\"eachSect\" /></w:footnotePr>";
        assertFalse(properties.applied("<w:sectPr>" + written + "</w:sectPr>").contains("eachSect"));
        assertEquals("<w:settings></w:settings>", properties.settings("<w:settings>" + written + "</w:settings>"));
    }

    @Test
    void keepsReferenceEndnoteStylesAndCopiesOnlyMissingStyles() {
        String foot = "<w:style w:styleId=\"FootnoteText\"><w:name w:val=\"footnote text\" /></w:style>";
        String end = "<w:style w:styleId=\"EndnoteText\"><w:rPr><w:sz w:val=\"18\" /></w:rPr></w:style>";
        String source = "<w:styles>" + foot + end + "</w:styles>";
        assertEquals(source, new EndnoteStyles().applied(source));
        assertTrue(new EndnoteStyles().applied("<w:styles>" + foot + "</w:styles>").contains("endnote text"));
    }
}
