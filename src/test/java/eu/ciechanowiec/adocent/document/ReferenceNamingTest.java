package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ReferenceNamingTest {

    @Test
    void blanksTheNamingOfAMacroAndKeepsTheWordsItShows() {
        assertEquals(
            "Read               a lint run   today.",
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

    @Test
    void leavesAReferenceShowingNoWordingOfItsOwnWhole() {
        String written = "Read <<intro>> and xref:#linting[] today.";
        assertEquals(written, new ReferenceNaming(written).blanked());
        assertEquals(written, new ReferenceNaming(written).shown());
    }

    @Test
    void takesTheNamingOutOfTheWordsAReaderReads() {
        assertEquals(
            "Read a lint run today.",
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
        assertEquals(written.length(), naming.past("Read a lint run today.".length()));
    }

    @Test
    void readsATextWritingNoReferenceAsItStands() {
        String written = "Read the writing guideline today.";
        assertEquals(written, new ReferenceNaming(written).shown());
        assertEquals(written.length(), new ReferenceNaming(written).at(written.length()));
    }
}
