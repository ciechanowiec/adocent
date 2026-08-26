package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a legalism standing in for the practitioner's word.
 *
 * <p>A legalism borrows the tone of a contract without borrowing any of its precision. The word a
 * practitioner would speak means the same thing and does not ask the reader to change register.
 */
record Formal() implements BuiltInCheck {

    private static final SwapSweep SWEEP = SwapSweep.of(
        "formal",
        "Legalism '%s' where the practitioner's word '%s' is due"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Formal");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
