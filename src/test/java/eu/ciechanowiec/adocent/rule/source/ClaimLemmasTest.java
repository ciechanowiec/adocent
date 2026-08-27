package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import org.junit.jupiter.api.Test;

/**
 * How a Polish claim says that what it rests on is a draft.
 *
 * <p>Polish says it in two ways where English says it in one: with a noun that inflects on its own,
 * and with a two-word phrase whose halves inflect together. The fixture corpus of the rule is written
 * in one language and cannot show either, so both are read here, in inflected forms rather than in
 * the dictionary forms the reading looks for, which is what the reading is for.
 */
class ClaimLemmasTest {

    private static final ClaimLemmas POLISH = new ClaimLemmas(Language.POLISH);

    @Test
    void readsAnInflectedNounAsTheAcknowledgement() {
        assertTrue(POLISH.acknowledged("Szkicu ustawy nie ogłoszono w Dzienniku Ustaw."));
    }

    @Test
    void readsAnInflectedPhraseAsTheAcknowledgement() {
        assertTrue(POLISH.acknowledged("W wersji roboczej ustawy termin wynosi 90 dni."));
    }

    @Test
    void readsAClaimSayingNeitherAsNoAcknowledgement() {
        assertFalse(POLISH.acknowledged("Termin przechowywania wynosi 90 dni kalendarzowych."));
    }

    @Test
    void readsTheHalvesOfThePhraseApartAsNoAcknowledgement() {
        assertFalse(POLISH.acknowledged("Wersja ustawy jest robocza."));
    }
}
