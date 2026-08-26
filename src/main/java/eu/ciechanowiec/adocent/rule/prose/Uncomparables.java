package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a degree modifier on an absolute adjective.
 *
 * <p>An absolute adjective names a state that a thing either is in or is not, so a degree modifier on
 * it asks the reader to imagine a scale that does not exist. Either the adjective holds, and the
 * modifier is noise, or a different adjective was meant.
 *
 * <p>The ported style wrote the degree modifiers as a raw expression and the absolute adjectives as a
 * token list, and joined the two, which bound the modifier to the first adjective of the list
 * alone. Binding it to the whole list is the same rule read as it was meant, and it is what makes
 * every one of the adjectives carry the check.
 */
record Uncomparables() implements BuiltInCheck {

    private static final String MODIFIED
        = "\\b(?:absolutely|most|more|less|least|very|quite|largely|extremely|increasingly"
            + "|kind of|mildy|hardly|greatly|sort of)\\s+(?:%s)\\b";

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.shaped(MODIFIED, "uncomparables"),
        "'%s' puts a degree modifier on an absolute adjective"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Uncomparables");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
