package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a longer variant where a shorter standard form exists.
 *
 * <p>Two spellings of one word make a reader wonder whether two things were meant. Settling on the
 * shorter standard form removes the question and shortens the sentence at the same time.
 */
record Needless() implements BuiltInCheck {

    private static final SwapSweep SWEEP = SwapSweep.of(
        "needless",
        "'%s' is the longer variant of '%s'"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Needless");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
