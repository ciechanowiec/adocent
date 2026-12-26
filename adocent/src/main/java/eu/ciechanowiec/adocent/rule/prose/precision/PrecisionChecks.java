package eu.ciechanowiec.adocent.rule.prose.precision;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Every prose rule about wording that names something other than what was meant.
 *
 * <p>The batch exists so that no one type has to name every prose rule.
 */
@UtilityClass
public final class PrecisionChecks {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public static List<BuiltInCheck> all() {
        return List.of(
            new Jargon(),
            new Uncomparables(),
            new Malapropisms(),
            new Oxymorons(),
            new Nonwords(),
            new Needless(),
            new Archaisms(),
            new Formal(),
            new Slang(),
            new RelativeTime()
        );
    }
}
