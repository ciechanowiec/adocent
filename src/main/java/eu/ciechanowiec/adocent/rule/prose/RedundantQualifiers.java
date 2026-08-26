package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a qualifier or pleonasm the shorter form already means.
 *
 * <p>A redundant qualifier repeats a part of the word it qualifies, so it adds length without adding
 * sense. The shorter form is the same claim and reads as the more confident one.
 */
record RedundantQualifiers() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("redundant-qualifiers"),
        "Redundant qualifier '%s', which the shorter form already means"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("RedundantQualifiers");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
