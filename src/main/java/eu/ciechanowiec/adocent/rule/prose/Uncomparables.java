package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a degree modifier on an absolute adjective.
 *
 * <p>An absolute adjective names a state that a thing either is in or is not, so a degree modifier on
 * it asks the reader to imagine a scale that does not exist. Either the adjective holds, and the
 * modifier is noise, or a different adjective was meant.
 *
 * <p>The degree modifiers are bound to the whole list of absolute adjectives rather than to its
 * first entry, which is what makes every one of the adjectives carry the check. An expression of
 * modifiers joined to a bare list of adjectives would bind the modifier to the first of them
 * alone.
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
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
