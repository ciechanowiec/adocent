package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A single-word spelling holding an upper-case letter is told, an all-lowercase spelling and a
 * multiword name are not, every expanded acronym is told, an engine told a subset of the words is
 * covered and told the rest, and an engine told a word outside them or in another language is not.
 */
class IgnoredSpellingsTest {

    private static final String CAPITALIZED = "Keycloak";

    private static final String MIXED = "pgVector";

    private static final String LOWERCASE = "pgvector";

    private static final String NAME = "Really Simple Security";

    private static final String ACRONYM = "OSGI";

    private static final AcronymExpansions NO_ACRONYMS = new AcronymExpansions(Set.of());

    @Test
    void tellsASingleWordSpellingHoldingAnUpperCaseLetter() {
        IgnoredSpellings told = IgnoredSpellings.of(
            Language.ENGLISH, new Vocabulary(Set.of(CAPITALIZED, MIXED)), NO_ACRONYMS
        );
        assertEquals(Set.of(CAPITALIZED, MIXED), told.words());
    }

    @Test
    void tellsNoAllLowercaseSpelling() {
        assertEquals(
            Set.of(),
            IgnoredSpellings.of(Language.ENGLISH, new Vocabulary(Set.of(LOWERCASE)), NO_ACRONYMS).words()
        );
    }

    @Test
    void tellsNoMultiwordName() {
        assertEquals(
            Set.of(),
            IgnoredSpellings.of(Language.ENGLISH, new Vocabulary(Set.of(NAME)), NO_ACRONYMS).words()
        );
    }

    @Test
    void tellsEveryExpandedAcronym() {
        assertEquals(
            Set.of(ACRONYM),
            IgnoredSpellings.of(
                Language.ENGLISH, new Vocabulary(Set.of()), new AcronymExpansions(Set.of(ACRONYM))
            ).words()
        );
    }

    @Test
    void coversAnEngineToldASubsetOfTheWords() {
        IgnoredSpellings both = new IgnoredSpellings(Language.ENGLISH, Set.of(CAPITALIZED, ACRONYM));
        assertTrue(both.covers(new IgnoredSpellings(Language.ENGLISH, Set.of(CAPITALIZED))));
        assertEquals(Set.of(ACRONYM), both.beyond(new IgnoredSpellings(Language.ENGLISH, Set.of(CAPITALIZED))));
    }

    @Test
    void coversNoEngineToldAWordOutsideTheWords() {
        IgnoredSpellings one = new IgnoredSpellings(Language.ENGLISH, Set.of(CAPITALIZED));
        assertFalse(one.covers(new IgnoredSpellings(Language.ENGLISH, Set.of(CAPITALIZED, ACRONYM))));
    }

    @Test
    void coversNoEngineOfAnotherLanguage() {
        IgnoredSpellings english = new IgnoredSpellings(Language.ENGLISH, Set.of(CAPITALIZED));
        assertFalse(english.covers(new IgnoredSpellings(Language.POLISH, Set.of(CAPITALIZED))));
    }
}
