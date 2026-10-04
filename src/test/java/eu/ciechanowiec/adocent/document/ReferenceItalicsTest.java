package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The marks of italics taken out of the text a reader is shown. A reader sees the slant of the words
 * and never the marks, so the rendered reading holds the words alone and carries an offset into them
 * back to the word as written rather than to the mark before it.
 */
class ReferenceItalicsTest {

    @Test
    void takesTheMarksOfSingleAndDoubleItalicsOutOfTheRenderedText() {
        assertEquals(
            "Raport roczny i Limit Dnia, oraz kaucja.", rendered("_Raport roczny_ i __Limit Dnia__, oraz _kaucja_.")
        );
    }

    @Test
    void leavesEscapedUnmatchedAndInWordUnderscoresAsWritten() {
        String written = "Read \\_draft_ and _draft and snake_case_name today.";
        assertEquals(written, rendered(written));
    }

    @Test
    void carriesAnOffsetInsideItalicsBackToTheWordRatherThanToTheMark() {
        String written = "The _first_ and __second__ terms.";
        ReferenceNaming naming = new ReferenceNaming(written, AnchorText.none(), true);
        int shown = naming.shown().indexOf("second");
        assertEquals("The first and second terms.", naming.shown());
        assertEquals(written.indexOf("second"), naming.at(shown));
        assertEquals(written.indexOf("second") + "second".length(), naming.past(shown + "second".length()));
    }

    @Test
    void keepsTheMarksOfItalicsWhereTheTextIsNotReadAsRendered() {
        String written = "The _first_ term.";
        assertEquals(written, new ReferenceNaming(written, AnchorText.none(), true).blanked());
        assertEquals(written, new ReferenceNaming(written).shown());
    }

    private static String rendered(String written) {
        return new ReferenceNaming(written, AnchorText.none(), true).shown();
    }
}
