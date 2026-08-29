package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VocabularyTest {

    private static final String NAME = "adocent";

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
