package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects sales vocabulary standing in for a concrete property.
 *
 * <p>Sales vocabulary asserts worth without stating a measurement, so a reader cannot check it and
 * cannot compare it with anything. The property the wording gestures at is what the sentence was
 * for, and it is always shorter to state than to advertise.
 */
record Marketing() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.anywhere("marketing"),
        "Sales vocabulary '%s' where a concrete property is due"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Marketing");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
