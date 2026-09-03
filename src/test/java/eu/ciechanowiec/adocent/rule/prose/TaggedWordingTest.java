package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A wording is read as its words with their parts of speech and base forms, each placed at the
 * offset it stands at, whether the engine reads the wording as one sentence or as several.
 */
class TaggedWordingTest {

    private static final String SENTENCE = "The framework performs the resolution of dependencies.";

    private static final int VERB = 2;

    private static final int VERB_START = 14;

    private static final int VERB_END = 22;

    private static final int SECOND_OPENER = 3;

    private static final int SECOND_OPENER_START = 9;

    private static final int GAPPED = 1;

    private static final int GAPPED_START = 8;

    @Test
    void tagsALightVerbWithItsLemma() {
        TaggedToken token = tokens(SENTENCE).get(VERB);
        assertTrue(token.tagged("VBZ"));
        assertTrue(token.lemmaAmong(Set.of("perform")));
    }

    @Test
    void dropsTheSentenceStartMarker() {
        assertEquals("The", tokens(SENTENCE).getFirst().surface());
    }

    @Test
    void placesAWordAtItsOffsetsIntoTheWording() {
        TaggedToken token = tokens(SENTENCE).get(VERB);
        assertEquals(VERB_START, token.start());
        assertEquals(VERB_END, token.end());
    }

    @Test
    void carriesOffsetsAcrossItsOwnSentenceSplit() {
        TaggedToken opener = tokens("It ends. It starts.").get(SECOND_OPENER);
        assertEquals("It", opener.surface());
        assertEquals(SECOND_OPENER_START, opener.start());
    }

    @Test
    void placesAWordAfterAMaskedGapAtItsOffset() {
        TaggedToken word = tokens("The     pool warms.").get(GAPPED);
        assertEquals("pool", word.surface());
        assertEquals(GAPPED_START, word.start());
    }

    private static List<TaggedToken> tokens(String wording) {
        return new TaggedWording(Language.ENGLISH).tokens(wording);
    }
}
