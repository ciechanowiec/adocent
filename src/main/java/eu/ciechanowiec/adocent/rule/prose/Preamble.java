package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a service-style opening standing before the first content sentence.
 *
 * <p>A document that opens by describing its own helpfulness has spent its first sentence on itself.
 * The first sentence is the one a reader is most likely to read, so it is the one that should
 * carry content.
 */
record Preamble() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("preamble"),
        "Service-style preamble '%s' stands before the first content sentence"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Preamble");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
