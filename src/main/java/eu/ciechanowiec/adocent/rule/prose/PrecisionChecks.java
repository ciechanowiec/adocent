package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every prose rule about wording that names something other than what was meant.
 *
 * <p>The batch exists so that no one type has to name thirty-eight rules.
 */
record PrecisionChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new Jargon(),
            new Uncomparables(),
            new Malapropisms(),
            new Oxymorons(),
            new Skunked(),
            new Nonwords(),
            new Needless(),
            new Archaisms(),
            new Formal(),
            new Slang()
        );
    }
}
