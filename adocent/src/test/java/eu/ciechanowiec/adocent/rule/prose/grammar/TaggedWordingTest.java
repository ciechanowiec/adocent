package eu.ciechanowiec.adocent.rule.prose.grammar;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TaggedWordingTest {

    private static final String SENTENCE = "The framework performs the resolution of dependencies.";

    private static final int VERB = 2;

    private static final int SECOND_OPENER = 3;

    @Test
    void retainsTheContextualVerbReading() {
        assertTrue(tokens(SENTENCE).get(VERB).tagged("VBZ"));
    }

    @Test
    void keepsWordOrderAcrossTheEngineSentenceSplit() {
        assertTrue(tokens("It ends. It starts.").get(SECOND_OPENER).tagged("PRP"));
    }

    @Test
    void reusesTheImmutableReadingOfTheSameWording() {
        assertSame(tokens(SENTENCE), tokens(SENTENCE));
    }

    private static List<TaggedToken> tokens(String wording) {
        return TaggedWording.tokens(wording);
    }
}
