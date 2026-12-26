package eu.ciechanowiec.adocent.convert.docx.note;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Note identifiers and the references to them change together while the notes and separators remain intact.
 */
class ConsecutiveNotesTest {

    private static final String FOOTNOTES = "word/footnotes.xml";

    private static final String DOCUMENT = "word/document.xml";

    private static final String SEPARATORS
        = "<w:footnote w:type=\"continuationSeparator\" w:id=\"0\"><w:p /></w:footnote>"
            + "<w:footnote w:type=\"separator\" w:id=\"-1\"><w:p /></w:footnote>";

    @Test
    void numbersSparseNotesFromJustPastTheSeparatorsInReferenceOrder() {
        DocxArchive result = ConsecutiveNotes.applied(
            archive(
                SEPARATORS + note("54", "Third.") + note("50", "First.") + note("52", "Second."),
                "<w:footnoteReference w:id=\"50\" /><w:t>Body text.</w:t><w:footnoteReference w:id=\"52\" />"
                    + "<w:footnoteReference w:id=\"54\" />"
            )
        );
        assertEquals(
            SEPARATORS + note("3", "Third.") + note("1", "First.") + note("2", "Second."),
            result.text(FOOTNOTES)
        );
        assertEquals(
            "<w:footnoteReference w:id=\"1\" /><w:t>Body text.</w:t><w:footnoteReference w:id=\"2\" />"
                + "<w:footnoteReference w:id=\"3\" />",
            result.text(DOCUMENT)
        );
        assertEquals(result.text(FOOTNOTES), ConsecutiveNotes.applied(result).text(FOOTNOTES));
    }

    @Test
    void startsPastTheHighestSeparatorWhateverItsIdentifier() {
        String separators
            = "<w:footnote w:type=\"separator\" w:id=\"0\" />"
                + "<w:footnote w:type=\"continuationSeparator\" w:id=\"1\" />";
        DocxArchive result = ConsecutiveNotes.applied(
            archive(separators + note("7", "Only."), "<w:footnoteReference w:id=\"7\" />")
        );
        assertEquals(separators + note("2", "Only."), result.text(FOOTNOTES));
        assertEquals("<w:footnoteReference w:id=\"2\" />", result.text(DOCUMENT));
    }

    @Test
    void placesAnUnreferencedNoteAfterTheReferencedOnes() {
        DocxArchive result = ConsecutiveNotes.applied(
            archive(
                SEPARATORS + note("60", "Orphan.") + note("62", "Referenced."),
                "<w:footnoteReference w:id=\"62\" /><w:footnoteReference w:id=\"62\" />"
            )
        );
        assertEquals(SEPARATORS + note("2", "Orphan.") + note("1", "Referenced."), result.text(FOOTNOTES));
        assertEquals(
            "<w:footnoteReference w:id=\"1\" /><w:footnoteReference w:id=\"1\" />", result.text(DOCUMENT)
        );
    }

    @Test
    void leavesAnArchiveWithoutNotesUnchanged() {
        DocxArchive original = new DocxArchive(
            Map.of(DOCUMENT, "<w:t>w:id=\"53\"</w:t>".getBytes(StandardCharsets.UTF_8))
        );
        assertEquals("<w:t>w:id=\"53\"</w:t>", ConsecutiveNotes.applied(original).text(DOCUMENT));
    }

    private static String note(String identifier, String text) {
        return "<w:footnote w:id=\"" + identifier + "\"><w:p><w:r><w:t>" + text + "</w:t></w:r></w:p></w:footnote>";
    }

    private static DocxArchive archive(String notes, String body) {
        DocxArchive empty = new DocxArchive(Map.of());
        return empty.with(FOOTNOTES, notes).with(DOCUMENT, body);
    }
}
