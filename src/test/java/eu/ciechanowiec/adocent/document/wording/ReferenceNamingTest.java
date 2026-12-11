package eu.ciechanowiec.adocent.document.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.inline.AnchorText;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReferenceNamingTest {

    private static final AnchorText LINTING = new AnchorText(Map.of("linting", "an audit"));

    @Test
    void blanksTheNamingOfAMacroAndKeepsTheWordsItShows() {
        assertEquals(
            "Read               a lint run^  today.",
            new ReferenceNaming("Read xref:#linting[a lint run^] today.").blanked()
        );
    }

    @Test
    void blanksTheNamingOfAnAngleBracketCrossReference() {
        assertEquals(
            "Read         the opening part   today.",
            new ReferenceNaming("Read <<intro,the opening part>> today.").blanked()
        );
    }

    /*
     * An anchor renders nothing at the place it is written at, so a reader of that place is shown
     * neither the identifier it declares nor the wording it declares beside it. That wording is
     * wording all the same, so the view reporting where wording stands keeps it.
     */
    @Test
    void takesAnInlineAnchorOutOfTheWordsAReaderReads() {
        String written = "The [[init,a lint run]] matters.";
        assertEquals("The        a lint run   matters.", new ReferenceNaming(written).blanked());
        assertEquals("The matters.", new ReferenceNaming(written).shown());
    }

    @Test
    void takesAnInlineAnchorLabellingNoPlaceOutOfThemToo() {
        String written = "The [[init]] matters.";
        assertEquals(written, new ReferenceNaming(written).blanked());
        assertEquals("The matters.", new ReferenceNaming(written).shown());
    }

    /*
     * A bibliography entry opens with a third bracket and is wording a reader is shown, so it is left
     * where it stands.
     */
    @Test
    void leavesABibliographyEntryWhereItStands() {
        String written = "[[[web-source]]] Example Source";
        assertEquals(written, new ReferenceNaming(written).blanked());
    }

    @Test
    void takesAReferenceShowingNoWordingOfItsOwnOutOfTheWordsAReaderReads() {
        String written = "Read <<intro>> and xref:#linting[] today.";
        assertEquals("Read <<intro>> and                 today.", new ReferenceNaming(written).blanked());
        assertEquals("Read <<intro>> and  today.", new ReferenceNaming(written).shown());
    }

    @Test
    void readsAReferenceShowingNoWordingOfItsOwnAsTheWordsItsAnchorSupplies() {
        assertEquals(
            "An an audit is important.",
            new ReferenceNaming("An xref:#linting[] is important.", LINTING).shown()
        );
    }

    /*
     * A view reporting where wording stands is read column for column against the sources, so words
     * the author wrote elsewhere are never put into it however plainly a reader is shown them.
     */
    @Test
    void blanksAReferenceRatherThanSupplyingTheWordsItsAnchorStates() {
        assertEquals(
            "An                 is important.",
            new ReferenceNaming("An xref:#linting[] is important.", LINTING).blanked()
        );
    }

    @Test
    void carriesAnOffsetOfSuppliedWordsBackToTheWholeReferenceTheyStandFor() {
        String written = "An xref:#linting[] is important.";
        ReferenceNaming naming = new ReferenceNaming(written, LINTING);
        assertEquals(0, naming.at(0));
        assertEquals(written.indexOf(" is"), naming.past("An an audit".length()));
        assertEquals(written.length(), naming.past(naming.shown().length()));
    }

    @Test
    void tellsTheSuppliedWordsApartFromTheWordsWrittenBesideThem() {
        ReferenceNaming naming = new ReferenceNaming("An xref:#linting[] is important.", LINTING);
        assertTrue(naming.inserted("An ".length(), "An an audit".length()));
        assertFalse(naming.inserted(0, "An an audit".length()));
        assertFalse(naming.inserted(0, 0));
    }

    @Test
    void takesTheNamingOutOfTheWordsAReaderReads() {
        assertEquals(
            "Read a lint run^ today.",
            new ReferenceNaming("Read xref:#linting[a lint run^] today.").shown()
        );
    }

    @Test
    void carriesAnOffsetOfTheShownWordsBackToTheTextAsWritten() {
        String written = "Read xref:#linting[a lint run^] today.";
        String words = "a lint run";
        ReferenceNaming naming = new ReferenceNaming(written);
        assertEquals(0, naming.at(0));
        assertEquals(written.indexOf(words), naming.at("Read ".length()));
        assertEquals(
            written.indexOf(words) + words.length(), naming.past("Read a lint run".length())
        );
        assertEquals(written.length(), naming.past("Read a lint run^ today.".length()));
    }

    @Test
    void retainsItalicReferenceLabelsAndTheirSourceMapping() {
        String written = "The reader selects the xref:#join-button[_Sign up_] button.";
        ReferenceNaming naming = new ReferenceNaming(written, AnchorText.none(), true);
        String shown = naming.shown();
        assertEquals("The reader selects the Sign up button.", shown);
        assertEquals(written.indexOf("Sign up"), naming.at(shown.indexOf("Sign up")));
        assertEquals(
            written.indexOf("Sign up") + "Sign up".length(),
            naming.past(shown.indexOf("Sign up") + "Sign up".length())
        );
        ReferenceNaming marked = new ReferenceNaming(written);
        assertEquals("The reader selects the _Sign up_ button.", marked.shown());
        assertEquals(written.indexOf("_Sign up_"), marked.at(marked.shown().indexOf("_Sign up_")));
        assertEquals(
            written.indexOf("_Sign up_") + "_Sign up_".length(),
            marked.past(marked.shown().indexOf("_Sign up_") + "_Sign up_".length())
        );
    }

    /*
     * A footnote renders as a mark rather than as wording, so the reading LanguageTool is given has
     * the whole macro out of it. The reading every other rule is given keeps it, because a rule about
     * the markup has the macro to read and needs it where it stands.
     */
    @Test
    void takesAFootnoteOutOfTheWordsAReaderReadsOnlyWhenAskedTo() {
        String written = "The claim rests on it.footnote:one[<<web>>, p. 12: \"+exact wording+\".]";
        assertEquals("The claim rests on it.", shownWithFootnotesOut(written));
        assertEquals(written, new ReferenceNaming(written).shown());
    }

    @Test
    void carriesAnOffsetPastARemovedFootnoteBackToTheTextAsWritten() {
        String written = "The report arrived,footnote:one[A source.] and the work began.";
        ReferenceNaming naming = new ReferenceNaming(written, AnchorText.none(), true);
        assertEquals("The report arrived, and the work began.", naming.shown());
        assertEquals(written.indexOf(" and"), naming.at("The report arrived,".length()));
        assertEquals(written.length(), naming.past(naming.shown().length()));
    }

    @Test
    void takesTwoFootnotesWrittenOneAfterTheOtherOutTogether() {
        String written = "The claim rests on both.footnote:one[First.]footnote:two[Second.] It holds.";
        assertEquals("The claim rests on both. It holds.", shownWithFootnotesOut(written));
    }

    @Test
    void takesAFootnoteOutWhereverInTheTextItIsWritten() {
        assertEquals(
            " The claim opens the line.",
            shownWithFootnotesOut("footnote:one[A source.] The claim opens the line.")
        );
        assertEquals(
            "The claim closes the line.",
            shownWithFootnotesOut("The claim closes the line.footnote:one[A source.]")
        );
    }

    private static String shownWithFootnotesOut(String written) {
        return new ReferenceNaming(written, AnchorText.none(), true).shown();
    }

    @Test
    void readsATextWritingNoReferenceAsItStands() {
        String written = "Read the writing guideline today.";
        assertEquals(written, new ReferenceNaming(written).shown());
        assertEquals(written.length(), new ReferenceNaming(written).at(written.length()));
    }
}
