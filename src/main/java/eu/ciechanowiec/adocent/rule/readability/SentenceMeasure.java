package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Sentence;
import java.util.Optional;

/**
 * One measurement of one sentence, against the cap the rule it belongs to declares.
 *
 * <p>Three of the rules of this group measure a sentence and object to the sentences that stand
 * above their cap, and what tells them apart is the measurement rather than the walk over the
 * document. The measurement is what each of them writes, and the walk is written once.
 */
@FunctionalInterface
interface SentenceMeasure {

    /**
     * Measures one sentence.
     *
     * @param sentence the sentence to measure, which a finding is raised against
     * @param wording  the author-written wording of that sentence, with the excluded contexts masked
     * @param cap      the figure the measurement may not stand above
     * @return the finding the measurement raised, or nothing when the sentence stands within the cap
     */
    Optional<Finding> of(Sentence sentence, String wording, int cap);
}
