package eu.ciechanowiec.adocent.document.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.inline.AnchorText;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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

    /*
     * The underscore opening italics runs straight into the address of a link it slants, and the link
     * is still a link to a reader. Its address stays naming, so only the words it shows are read.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Visit _http://gate-guide.example[gate-guide.example]_ today.|Visit gate-guide.example today.",
            "Visit _link:https://gate-guide.example[the gate guide]_ today.|Visit the gate guide today.",
            "Visit __https://gates.example[gates.example^]__ today.|Visit gates.example today.",
            "Visit *http://gate-guide.example[gate-guide.example]* today.|Visit *gate-guide.example* today.",
            "Zgłoś się na _http://wojsko-polskie.pl[wojsko-polskie.pl]_ lub w centrum.|"
                + "Zgłoś się na wojsko-polskie.pl lub w centrum.",
            "Zgłoś się na _link:https://wojsko-polskie.pl[stronie wojska]_ lub w centrum.|"
                + "Zgłoś się na stronie wojska lub w centrum.",
            "Zgłoś się na __https://wojsko.pl[wojsko.pl^]__ lub w centrum.|Zgłoś się na wojsko.pl lub w centrum.",
            "Zgłoś się na *http://wojsko-polskie.pl[wojsko-polskie.pl]* lub w centrum.|"
                + "Zgłoś się na *wojsko-polskie.pl* lub w centrum."
        }
    )
    void readsOnlyTheWordsALinkInItalicsShows(String written, String shown) {
        assertEquals(shown, rendered(written));
    }

    /*
     * A letter or a digit running into a scheme makes it part of a word, which no reader takes for
     * a link, so that word is read as written.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "Read the xhttp://gate-guide.example[guide] note.", "Przeczytaj notę 2https://wojsko-polskie.pl[strona]."
        }
    )
    void leavesASchemeRunningOnFromAWordAsWritten(String written) {
        assertEquals(written, rendered(written));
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
