package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a form that is not standard English.
 *
 * <p>A form outside the standard costs the reader a stop to work out what was meant, and it puts the
 * whole sentence in doubt while they do. The standard form is the same length and carries the same
 * meaning.
 */
record Nonwords() implements BuiltInCheck {

    private static final SwapSweep SWEEP = SwapSweep.of(
        "nonwords",
        "'%s' is not standard English, where '%s' is"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Nonwords");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
