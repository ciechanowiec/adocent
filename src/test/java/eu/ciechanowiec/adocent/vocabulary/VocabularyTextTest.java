package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import org.junit.jupiter.api.Test;

class VocabularyTextTest {

    private static final String ORIGIN = ".adocent/vocabulary.txt";

    @Test
    void readsTheTermsInTheOrderTheyAreWritten() {
        assertEquals(
            List.of(new VocabularyTerm("adocent"), new VocabularyTerm("Morfologik")),
            new VocabularyText(ORIGIN, "adocent\nMorfologik\n").terms()
        );
    }

    @Test
    void passesOverBlankLinesAndComments() {
        assertEquals(
            List.of(new VocabularyTerm("adocent")),
            new VocabularyText(ORIGIN, "# a comment\n\n   \n  adocent  \n").terms()
        );
    }

    @Test
    void readsNoTermFromAnEmptyFile() {
        assertEquals(List.of(), new VocabularyText(ORIGIN, "").terms());
    }

    @Test
    void namesTheFileAndTheLineOfAnEntryThatIsNoTerm() {
        VocabularyText written = new VocabularyText(ORIGIN, "adocent\ntwo  words\n");
        FailedRunException failure = assertThrows(FailedRunException.class, written::terms);
        assertEquals(
            "Line 2 of the vocabulary %s writes two  words, which is not a term".formatted(ORIGIN),
            failure.getMessage()
        );
    }
}
