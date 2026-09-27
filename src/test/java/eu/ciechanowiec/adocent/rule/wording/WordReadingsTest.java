package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.languagetool.AnalyzedToken;

/**
 * What the dictionary readings of a word establish, and what a word without them establishes.
 */
class WordReadingsTest {

    private static final WordReadings POLISH = new WordReadings(Language.POLISH);

    @Test
    void readsAKnownWordWithItsLemmaAndTag() {
        assertTrue(POLISH.reads("pliki", "subst:pl", "plik"));
        assertFalse(POLISH.reads("pliki", "verb", "plik"));
        assertFalse(POLISH.reads("pliki", "subst:pl", "stół"));
    }

    @Test
    void readsTheSameWordAgainFromMemory() {
        assertEquals(POLISH.of("Pliki"), POLISH.of("pliki"));
    }

    @Test
    void givesAnUnknownWordNoReading() {
        assertEquals(List.of(), POLISH.of("qxzvbn"));
    }

    @Test
    void readsAMissingLemmaAndTagAsNothing() {
        AnalyzedToken bare = new AnalyzedToken("plik", null, null);
        assertEquals("", WordReadings.lemma(bare));
        assertFalse(WordReadings.tagged(bare, "subst"));
    }
}
