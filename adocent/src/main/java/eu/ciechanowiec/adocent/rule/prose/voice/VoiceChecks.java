package eu.ciechanowiec.adocent.rule.prose.voice;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Every prose rule about who a document speaks as, who it speaks to, and how loudly.
 *
 * <p>The batch exists so that no one type has to name every prose rule.
 */
@UtilityClass
public final class VoiceChecks {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public static List<BuiltInCheck> all() {
        return List.of(
            new Apologizing(),
            new Hyperbole(),
            new GenderedPronoun(),
            new GenderedTerms(),
            new OffensiveTerms(),
            new Cursing(),
            new Exclamation()
        );
    }
}
