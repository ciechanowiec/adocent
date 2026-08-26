package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a term whose disputed sense makes the sentence ambiguous.
 *
 * <p>A skunked term has two live senses and no way for the sentence to say which one is meant, so
 * half the readers take the opposite of the intended reading. A word with one sense costs nothing
 * and removes the fork.
 */
record Skunked() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("skunked"),
        "'%s' is disputed enough to leave the sentence ambiguous"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Skunked");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
