package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every prose rule about wording that fills space without carrying content.
 *
 * <p>The batch exists so that no one type has to name thirty-nine rules.
 */
record AntiFluffChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new Marketing(),
            new Weasel(),
            new Patronizing(),
            new Hedging(),
            new FillerPhrases(),
            new Preamble(),
            new RedundantQualifiers(),
            new TooWordy(),
            new Cliches(),
            new BuriedVerb(),
            new Restatement()
        );
    }
}
