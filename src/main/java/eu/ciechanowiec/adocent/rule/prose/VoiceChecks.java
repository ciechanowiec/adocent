package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every prose rule about who a document speaks as, who it speaks to, and how loudly.
 *
 * <p>The batch exists so that no one type has to name thirty-eight rules.
 */
record VoiceChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new Apologizing(),
            new Hyperbole(),
            new FirstPerson(),
            new FirstPersonPlural(),
            new GenderedPronoun(),
            new GenderedTerms(),
            new OffensiveTerms(),
            new Cursing(),
            new Exclamation()
        );
    }
}
