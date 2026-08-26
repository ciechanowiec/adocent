package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a phrase softening a claim instead of stating its bound.
 *
 * <p>A hedge asks the reader to discount the sentence by an amount the sentence never names. Where a
 * claim really is bounded, the bound belongs in it. Where the gap is knowledge, naming the gap is
 * the honest form.
 */
record Hedging() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("hedging"),
        "Hedge '%s' softens the claim instead of stating its bound"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Hedging");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
