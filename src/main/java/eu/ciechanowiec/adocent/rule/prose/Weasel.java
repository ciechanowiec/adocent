package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a qualifier that weakens a claim without narrowing it.
 *
 * <p>A weasel word leaves the claim exactly as broad as it was and only makes the writer sound less
 * sure of it. Either the bound is known, and stating it is shorter, or it is not, and the sentence
 * should say so.
 */
record Weasel() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("weasel"),
        "Weasel word '%s' weakens the claim without narrowing it"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Weasel");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
