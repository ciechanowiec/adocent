package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VocabularySyntaxTest {

    @Test
    void acceptsAPlainWord() {
        assertTrue(new VocabularySyntax().accepts("AsciidoctorJ"));
    }

    @Test
    void acceptsABracketedFirstLetter() {
        assertTrue(new VocabularySyntax().accepts("[Ss]ubcommand"));
    }

    @Test
    void acceptsAWordThatCarriesPunctuation() {
        assertTrue(new VocabularySyntax().accepts("JCR's"));
    }

    @Test
    void acceptsAnExactMultiwordName() {
        assertTrue(new VocabularySyntax().accepts("Really Simple Security"));
    }

    @Test
    void acceptsABracketedFirstLetterOnAMultiwordName() {
        assertTrue(new VocabularySyntax().accepts("[Rr]eally Simple Security"));
    }

    /*
     * The specification calls three forms invalid, and these are them: a bracket that is not a pair
     * of characters at the front, whitespace other than one separating space, repeated spaces, and
     * an entry that spells no word. Regular expression syntax is none of those and is admitted,
     * because the specification says such an entry does not work rather than that it is refused: it
     * accepts the characters it is written in, which is a spelling no document holds.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "sub[Cc]ommand", "[Ssz]ubcommand", "[S]ubcommand", "[Ss]ubcommand]",
            "two  words", "two\twords", "two\nwords", "---", ""
        }
    )
    void refusesEveryFormTheSpecificationCallsInvalid(CharSequence written) {
        assertFalse(new VocabularySyntax().accepts(written));
    }

    @ParameterizedTest
    @ValueSource(strings = {"colou?r", "hardcod\\w*", "(one|other)"})
    void admitsRegularExpressionSyntaxAsTheCharactersItIsWrittenIn(CharSequence written) {
        assertTrue(new VocabularySyntax().accepts(written));
    }
}
