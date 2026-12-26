package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class VocabularyTermTest {

    @Test
    void acceptsTheOneSpellingItIsWrittenIn() {
        assertEquals(Set.of("AsciidoctorJ"), new VocabularyTerm("AsciidoctorJ").forms());
    }

    @Test
    void acceptsBothCasesOfABracketedFirstLetter() {
        assertEquals(
            Set.of("Subcommand", "subcommand"), new VocabularyTerm("[Ss]ubcommand").forms()
        );
    }

    @Test
    void acceptsOneSpellingWhenBothBracketedCharactersAreTheSame() {
        assertEquals(Set.of("Ssubcommand"), new VocabularyTerm("[SS]subcommand").forms());
    }

    @Test
    void acceptsBothCasesOfABracketedMultiwordName() {
        assertEquals(
            Set.of("Really Simple Security", "really Simple Security"),
            new VocabularyTerm("[Rr]eally Simple Security").forms()
        );
    }
}
