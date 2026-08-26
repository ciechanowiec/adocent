package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VocabularyTest {

    @Test
    void acceptsASpellingItWasAssembledWith() {
        assertTrue(new Vocabulary(Set.of("adocent")).accepts("adocent"));
    }

    @Test
    void acceptsNoSpellingThatDiffersInCase() {
        assertFalse(new Vocabulary(Set.of("adocent")).accepts("Adocent"));
    }

    @Test
    void staysTheVocabularyItWasAssembledAs() {
        Set<String> given = new HashSet<>(Set.of("adocent"));
        Vocabulary assembled = new Vocabulary(given);
        given.add("Morfologik");
        assertEquals(Set.of("adocent"), assembled.accepted());
    }

    @Test
    void takesNoSpellingAfterItWasAssembled() {
        Set<String> accepted = new Vocabulary(Set.of("adocent")).accepted();
        assertThrows(UnsupportedOperationException.class, () -> accepted.add("Morfologik"));
    }
}
