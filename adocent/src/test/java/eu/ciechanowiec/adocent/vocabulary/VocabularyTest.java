package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VocabularyTest {

    private static final String NAME = "adocent";

    private static final String PHRASE = "Really Simple Security";

    private static final String SIMPLE = "Simple";

    @Test
    void acceptsASpellingItWasAssembledWith() {
        assertTrue(new Vocabulary(Set.of(NAME)).accepts(NAME));
    }

    @Test
    void acceptsNoSpellingThatDiffersInCase() {
        assertFalse(new Vocabulary(Set.of(NAME)).accepts("Adocent"));
    }

    @Test
    void fixesTheCaseOfATermItAcceptsInOneCaseAlone() {
        assertTrue(new Vocabulary(Set.of(NAME)).fixes(NAME));
    }

    @Test
    void fixesTheCaseOfNoTermItAcceptsInEitherCase() {
        assertFalse(new Vocabulary(Set.of("servlet", "Servlet")).fixes("servlet"));
    }

    @Test
    void fixesTheCaseOfNoTermItNeverAccepted() {
        assertFalse(new Vocabulary(Set.of(NAME)).fixes("Adocent"));
    }

    @Test
    void fixesTheCaseOfNoTermThatOpensWithoutALetter() {
        assertFalse(new Vocabulary(Set.of("2FA")).fixes("2FA"));
    }

    @Test
    void fixesNoCaseForAMultiwordName() {
        assertFalse(new Vocabulary(Set.of(PHRASE)).fixes(PHRASE));
    }

    @Test
    void givesOnlyItsMultiwordEntriesAsNames() {
        assertEquals(Set.of(PHRASE), new Vocabulary(Set.of(NAME, PHRASE)).names());
    }

    @Test
    void placesEveryComponentInsideTheCompleteExactName() {
        Vocabulary vocabulary = new Vocabulary(Set.of(PHRASE));
        String wording = "The Really Simple Security plugin runs.";
        int simple = wording.indexOf(SIMPLE);
        assertFalse(vocabulary.outsideName(wording, simple, simple + SIMPLE.length()));
    }

    @Test
    void placesAComponentOutsideAPartialPhrase() {
        Vocabulary vocabulary = new Vocabulary(Set.of(PHRASE));
        String wording = "The Really Simple task runs.";
        int simple = wording.indexOf(SIMPLE);
        assertTrue(vocabulary.outsideName(wording, simple, simple + SIMPLE.length()));
    }

    @Test
    void requiresWordBoundariesAroundAName() {
        Vocabulary vocabulary = new Vocabulary(Set.of(PHRASE));
        String wording = "NotReally Simple SecurityExtra";
        int simple = wording.indexOf(SIMPLE);
        assertTrue(vocabulary.outsideName(wording, simple, simple + SIMPLE.length()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"The _Really Simple Security_ plugin", "The __Really Simple Security__ plugin"})
    void acceptsPairedItalicBoundariesAroundTheCompleteName(String wording) {
        Vocabulary vocabulary = new Vocabulary(Set.of(PHRASE));
        int simple = wording.indexOf(SIMPLE);
        assertFalse(vocabulary.outsideName(wording, simple, simple + SIMPLE.length()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "prefix_Really Simple Security_", "_Really Simple Security_suffix",
            "_Really Simple Security_Extra", "prefix__Really Simple Security__",
            "__Really Simple Security__suffix", "\\_Really Simple Security_",
            "_Really Simple Security__", "__Really Simple Security_", "_Really Simple Security"
        }
    )
    void doesNotTreatIdentifierUnderscoresOrInvalidItalicDelimitersAsNameBoundaries(String wording) {
        Vocabulary vocabulary = new Vocabulary(Set.of(PHRASE));
        int simple = wording.indexOf(SIMPLE);
        assertTrue(vocabulary.outsideName(wording, simple, simple + SIMPLE.length()));
    }

    @Test
    void acceptsAPossessiveBoundaryAfterAName() {
        Vocabulary vocabulary = new Vocabulary(Set.of(PHRASE));
        String wording = "Really Simple Security's setting";
        int simple = wording.indexOf(SIMPLE);
        assertFalse(vocabulary.outsideName(wording, simple, simple + SIMPLE.length()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The Really Simple Security plugin runs.", "The Really Simple task runs.",
            "NotReally Simple SecurityExtra", "The __Really Simple Security__ plugin",
            "prefix_Really Simple Security_", "Really Simple Security's setting",
            "Simple and Really Simple Security, then Really Simple"
        }
    )
    void answersFromOccurrencesFoundOnceAsItAnswersPerStretch(String wording) {
        Vocabulary vocabulary = new Vocabulary(Set.of(PHRASE, "Simple Security", NAME));
        TermText text = new TermText(wording);
        List<MatchResult> names = vocabulary.nameOccurrences(text);
        List<Boolean> once = IntStream.range(0, wording.length() - SIMPLE.length())
            .mapToObj(from -> text.outside(names, from, from + SIMPLE.length())).toList();
        List<Boolean> each = IntStream.range(0, wording.length() - SIMPLE.length())
            .mapToObj(from -> vocabulary.outsideName(wording, from, from + SIMPLE.length())).toList();
        assertEquals(each, once);
    }

    @Test
    void placesAStretchBeforeTheCompleteNameOutsideIt() {
        Vocabulary vocabulary = new Vocabulary(Set.of(PHRASE));
        String wording = "The Really Simple Security plugin runs.";
        assertTrue(vocabulary.outsideName(wording, 0, "The".length()));
    }

    @Test
    void staysTheVocabularyItWasAssembledAs() {
        Set<String> given = new HashSet<>(Set.of(NAME));
        Vocabulary assembled = new Vocabulary(given);
        given.add("Morfologik");
        assertEquals(Set.of(NAME), assembled.accepted());
    }

    @Test
    void takesNoSpellingAfterItWasAssembled() {
        Set<String> accepted = new Vocabulary(Set.of(NAME)).accepted();
        assertThrows(UnsupportedOperationException.class, () -> accepted.add("Morfologik"));
    }
}
